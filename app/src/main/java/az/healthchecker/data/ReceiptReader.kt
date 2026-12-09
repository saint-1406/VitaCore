package az.healthchecker.data
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import az.healthchecker.domain.*
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reads an e-kassa receipt: downloads the public receipt picture for the fiscal ID (the only request, to
 * monitoring.e-kassa.gov.az, the same picture the QR link shows) and recognises its text on the phone.
 */
object ReceiptReader {
    private const val HOST="monitoring.e-kassa.gov.az"
    private const val MAX_BYTES=4*1024*1024

    class Failure(message:String):Exception(message)

    fun download(fiscalId:String):ByteArray {
        val url=URL(receiptImageUrl(fiscalId))
        require(url.protocol=="https"&&url.host==HOST)
        val c=try{url.openConnection() as HttpURLConnection}catch(e:IOException){throw Failure(offline())}
        try {
            c.instanceFollowRedirects=false;c.connectTimeout=20_000;c.readTimeout=30_000;c.useCaches=false
            c.setRequestProperty("Accept","image/*")
            val code=try{c.responseCode}catch(e:IOException){throw Failure(offline())}
            if(code==404||code==400)throw Failure(tr("Чек с таким фискальным ID не найден","No receipt with this fiscal ID"))
            // 209: e-kassa does not have the receipt (yet) and sends a "Receipt is not found" picture instead.
            if(code==209)throw Failure(notYet())
            if(code!=200)throw Failure(tr("Сервис e-kassa ответил ошибкой ","The e-kassa service answered with error ")+code)
            if(c.contentType?.startsWith("image/")!=true)throw Failure(tr("Сервис e-kassa не вернул картинку чека — возможно, чек ещё не дошёл до налоговой","The e-kassa service sent no receipt picture — the receipt may not have reached the tax service yet"))
            val out=ByteArrayOutputStream();val buf=ByteArray(32*1024)
            c.inputStream.use{input->while(true){val n=input.read(buf);if(n<0)break;out.write(buf,0,n);if(out.size()>MAX_BYTES)throw Failure(tr("Картинка чека слишком большая","The receipt picture is too large"))}}
            return out.toByteArray()
        } catch(e:IOException){throw Failure(offline())} finally{c.disconnect()}
    }
    private val ocrAvailable:Boolean by lazy { try{System.loadLibrary("mlkit_google_ocr_pipeline");true}catch(e:Throwable){false} }
    private fun unsupported()=tr("На этом устройстве распознавание чеков недоступно — откройте чек в браузере","Receipt reading is not available on this device — open the receipt in a browser")
    private fun notYet()=tr("Этого чека пока нет в e-kassa. Магазины передают чеки в налоговую с задержкой — обычно за несколько часов, иногда до 7 дней. Сохраните чек и отсканируйте его позже",
        "This receipt is not on e-kassa yet. Shops send receipts to the tax service with a delay — usually within hours, sometimes up to 7 days. Keep the receipt and scan it later")
    private fun offline()=tr("Нет связи с сервисом e-kassa. Проверьте интернет и повторите","Cannot reach the e-kassa service. Check the internet and try again")

    /** Recognised words with boxes; the narrow receipt picture is enlarged first so small print reads reliably. */
    suspend fun recognize(bytes:ByteArray):Pair<List<OcrWord>,Int> {
        val src=BitmapFactory.decodeByteArray(bytes,0,bytes.size)?:throw Failure(tr("Не удалось открыть картинку чека","Could not open the receipt picture"))
        val k=if(src.width<900)3 else 1
        val bmp=if(k>1)Bitmap.createScaledBitmap(src,src.width*k,src.height*k,true) else src
        // Release builds carry the recognition library for ARM phones only. ML Kit loads it on its own
        // worker thread, where a missing library crashes the app, so it is loaded here first.
        if(!ocrAvailable) throw Failure(unsupported())
        val recognizer=try{TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)}catch(e:Throwable){throw Failure(unsupported())}
        try {
            val text=suspendCancellableCoroutine{cont->
                recognizer.process(InputImage.fromBitmap(bmp,0))
                    .addOnSuccessListener{cont.resume(it)}
                    .addOnFailureListener{cont.resumeWithException(Failure(tr("Не удалось распознать чек","Could not read the receipt")))}
            }
            val words=text.textBlocks.flatMap{b->b.lines.flatMap{l->l.elements.mapNotNull{e->e.boundingBox?.let{r->OcrWord(e.text,r.left,r.top,r.right,r.bottom)}}}}
            return words to bmp.width
        } finally { recognizer.close() }
    }

    suspend fun read(fiscalId:String):Pair<ParsedReceipt,ByteArray> {
        val bytes=download(fiscalId)
        val (words,width)=recognize(bytes)
        return parseReceipt(words,width) to bytes
    }
}
