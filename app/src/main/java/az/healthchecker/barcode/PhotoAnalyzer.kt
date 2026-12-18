package az.healthchecker.barcode

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.graphics.scale
import az.healthchecker.domain.*
import com.googlecode.tesseract.android.TessBaseAPI
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.tensorflow.lite.Interpreter
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Serialise native engines to bound memory on older phones. Never persist OCR text. */
object PhotoAnalyzer {
    private val lock=Mutex()

    /** Explicit OCR bypasses recognition of barcodes and preserves label line breaks and numbers. */
    suspend fun readText(context:Context,file:File):String=withContext(Dispatchers.IO) {
        lock.withLock {
            ensureActive()
            val image=requireNotNull(BitmapFactory.decodeFile(file.path))
            try { recognize(context,image).trim() } finally { image.recycle() }
        }
    }

    suspend fun read(context:Context,file:File):PhotoReading=withContext(Dispatchers.IO) {
        lock.withLock {
            ensureActive()
            val image=requireNotNull(BitmapFactory.decodeFile(file.path))
            try {
                val barcode=runCatching { decodeBarcodeImage(image) }.getOrNull()
                val qr=runCatching { decodeBarcodeImage(image,ScanKind.QR) }.getOrNull()
                val receiptLink=qr!=null && (runCatching { parseQr(qr) }.getOrNull() as? QrContent.Text)?.receipt==true
                if(!receiptLink && (barcode!=null || qr!=null))
                    return@withLock PhotoReading(code=(barcode ?: qr)?.take(MAX_QR_TEXT_LENGTH))
                ensureActive()
                val visual=if(qr==null) optionalEngine { classify(context,image) } else null
                ensureActive()
                val text=optionalEngine { recognize(context,image) }.orEmpty()
                interpretPhoto(qr,text,visual)
            } finally { image.recycle() }
        }
    }

    private fun <T> optionalEngine(block:()->T):T? = try { block() }
        catch(e:CancellationException){ throw e }
        catch(_:Exception){ null }
        catch(_:LinkageError){ null }

    private fun recognize(context:Context,image:Bitmap):String {
        val root=File(context.noBackupFilesDir,"ocr-4.1.0")
        val data=File(root,"tessdata")
        data.mkdirs()
        for(lang in listOf("rus","eng","aze")) {
            val target=File(data,"$lang.traineddata")
            if(!target.exists()) {
                val tmp=File(data,"$lang.tmp")
                context.assets.open("vision/"+target.name).use { input -> tmp.outputStream().use { input.copyTo(it) } }
                check(tmp.renameTo(target))
            }
        }
        val api=TessBaseAPI()
        try {
            check(api.init(root.path,"rus+eng+aze"))
            api.setPageSegMode(TessBaseAPI.PageSegMode.PSM_SINGLE_BLOCK)
            api.setImage(image)
            return api.getUTF8Text().orEmpty()
        } finally { api.recycle() }
    }

    // ImageNet ids include the model's background class at index 0.
    private val names=listOf("guacamole","consomme","hot pot","trifle","ice cream","popsicle","baguette","bagel",
        "pretzel","cheeseburger","hot dog","mashed potato","cabbage","broccoli","cauliflower","zucchini",
        "spaghetti squash","acorn squash","butternut squash","cucumber","artichoke","bell pepper","cardoon","mushroom",
        "apple","strawberry","orange","lemon","fig","pineapple","banana","jackfruit","custard apple","pomegranate",
        null,"carbonara","chocolate syrup","dough","meat loaf","pizza","pot pie","burrito","red wine","espresso",null,"eggnog")
    private val russian=listOf("гуакамоле","бульон","хот пот","трайфл","мороженое","фруктовый лёд","багет","бублик",
        "крендель","чизбургер","хот дог","картофельное пюре","капуста","брокколи","цветная капуста","кабачок",
        "тыква","тыква","тыква","огурец","артишок","перец сладкий","кардон","грибы",
        "яблоко","клубника","апельсин","лимон","инжир","ананас","банан","джекфрут","аннона","гранат",
        null,"карбонара","шоколадный сироп","тесто","мясной рулет","пицца","пирог","буррито","красное вино","эспрессо",null,"эггног")

    internal fun classify(context:Context,image:Bitmap):String? {
        val model=context.assets.open("vision/model.tflite").use { it.readBytes() }
        val buffer=ByteBuffer.allocateDirect(model.size).order(ByteOrder.nativeOrder()).apply { put(model);rewind() }
        val side=minOf(image.width,image.height)
        val square=Bitmap.createBitmap(image,(image.width-side)/2,(image.height-side)/2,side,side)
        val scaled=square.scale(224,224,true)
        val pixels=IntArray(224*224)
        scaled.getPixels(pixels,0,224,0,0,224,224)
        if(scaled!==image && scaled!==square) scaled.recycle()
        if(square!==image) square.recycle()
        val input=ByteBuffer.allocateDirect(pixels.size*3).order(ByteOrder.nativeOrder())
        pixels.forEach { input.put((it shr 16).toByte()).put((it shr 8).toByte()).put(it.toByte()) }
        input.rewind()
        val scores=ByteArray(1001)
        Interpreter(buffer,Interpreter.Options().setNumThreads(2)).use { it.run(input,arrayOf(scores)) }
        val id=scores.indices.maxBy { scores[it].toInt() and 255 }
        if((scores[id].toInt() and 255)<100) return null
        return (if(Lang.en) names else russian).getOrNull(id-925)
    }
}