package az.healthchecker.ui.explore

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import az.healthchecker.barcode.OfflineBarcodeCatalog
import az.healthchecker.barcode.NutritionBasis
import az.healthchecker.data.ExploreRepository
import az.healthchecker.data.HealthRepository
import az.healthchecker.domain.*
import az.healthchecker.ui.plain
import az.healthchecker.explore.WalkTracking
import az.healthchecker.explore.LocationSearchProgress
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Base64
import java.util.UUID

class ExploreViewModel(app:Application):AndroidViewModel(app) {
    private val context=app.applicationContext
    val repository=ExploreRepository(context)
    private val health by lazy{HealthRepository(context)}
    val snapshot=MutableStateFlow(ExploreSnapshot())
    val busy=MutableStateFlow(false)
    val error=MutableStateFlow<String?>(null)
    val recording=WalkTracking.state
    val locating=MutableStateFlow<LocationSearchProgress?>(null)
    @Volatile private var locateJob:Job?=null
    init {
        viewModelScope.launch(Dispatchers.IO){
            try {WalkTracking.reconcile(context);repository.snapshots.collect{snapshot.value=it}}
            catch(e:CancellationException){throw e}
            catch(e:Exception){error.value=tr("Не удалось открыть находки: ","Could not open findings: ")+e.message}
        }
    }
    private fun action(block:suspend ()->Unit) {
        if(busy.value)return
        busy.value=true
        viewModelScope.launch(Dispatchers.IO){
            try{block()}
            catch(e:CancellationException){throw e}
            catch(e:Exception){error.value=e.message?:tr("Не удалось сохранить изменения","Could not save changes")}
            finally{busy.value=false}
        }
    }
    fun saveFinding(f:Finding,photo:String?,remove:Boolean,done:(Finding)->Unit)=action {
        val saved=repository.saveFinding(f,photo?.let{Base64.getDecoder().decode(it)},remove)
        snapshot.value=repository.exportSnapshot();withContext(Dispatchers.Main){done(saved)}
    }
    /** "Quick photo": a finding with only the picture and a dated placeholder name, to be described later. */
    fun quickPhoto(photo:String,done:(Finding)->Unit={})=action {
        val now=System.currentTimeMillis()
        val stamp=java.time.format.DateTimeFormatter.ofPattern("dd.MM HH:mm").format(java.time.Instant.ofEpochMilli(now).atZone(java.time.ZoneId.systemDefault()))
        val saved=repository.saveFinding(Finding(UUID.randomUUID().toString(),tr("Фото ","Photo ")+stamp,pending=true,createdAt=now,updatedAt=now),Base64.getDecoder().decode(photo))
        snapshot.value=repository.exportSnapshot();withContext(Dispatchers.Main){done(saved)}
    }
    fun favorite(f:Finding)=action{repository.saveFinding(f.copy(favorite=!f.favorite,updatedAt=System.currentTimeMillis()));snapshot.value=repository.exportSnapshot()}
    fun deleteFinding(f:Finding,done:()->Unit)=action{repository.deleteFinding(f.id);snapshot.value=repository.exportSnapshot();withContext(Dispatchers.Main){done()}}
    fun savePlace(p:SavedPlace,done:(SavedPlace)->Unit)=action{repository.savePlace(p);snapshot.value=repository.exportSnapshot();withContext(Dispatchers.Main){done(p)}}
    fun deletePlace(p:SavedPlace,done:()->Unit)=action{repository.deletePlace(p.id);snapshot.value=repository.exportSnapshot();withContext(Dispatchers.Main){done()}}
    fun startWalk(id:String?=null,done:()->Unit={})=action{WalkTracking.start(context,id);snapshot.value=repository.exportSnapshot();withContext(Dispatchers.Main){done()}}
    fun pauseWalk()=action{WalkTracking.pause(context);snapshot.value=repository.exportSnapshot()}
    fun finishWalk()=action{WalkTracking.finish(context);snapshot.value=repository.exportSnapshot()}
    fun deleteWalk(w:Walk)=action{repository.deleteWalk(w.id);snapshot.value=repository.exportSnapshot()}
    fun locate(done:(TrackPoint)->Unit) {
        if(busy.value)return
        busy.value=true;error.value=null
        val job=viewModelScope.launch(Dispatchers.IO,start=CoroutineStart.LAZY) {
            try {
                val point=WalkTracking.currentPosition(context){locating.value=it}
                withContext(Dispatchers.Main){done(point)}
            } catch(e:CancellationException){throw e}
            catch(e:Exception){error.value=e.message?:tr("Не удалось определить место","Could not find your location")}
        }
        locateJob=job
        // Install cleanup before dispatch: cancellation can happen before the worker enters its body.
        job.invokeOnCompletion {
            if(locateJob===job){locating.value=null;locateJob=null;busy.value=false}
        }
        job.start()
    }
    fun cancelLocate(){locateJob?.cancel()}
    /** Findings from a scanned QR list; names already saved (case-insensitive) are skipped. */
    fun addFindings(names:List<String>,done:(Int)->Unit)=action {
        val existing=repository.exportSnapshot().findings.map{it.name.trim().lowercase()}.toSet()
        val fresh=names.map{it.trim().take(MAX_QR_ITEM_LENGTH)}.filter{it.isNotEmpty()&&it.lowercase() !in existing}.distinctBy{it.lowercase()}
        val now=System.currentTimeMillis()
        fresh.forEachIndexed{i,name->repository.saveFinding(Finding(UUID.randomUUID().toString(),name,notes=tr("Из QR-списка","From a QR list"),createdAt=now+i,updatedAt=now+i))}
        snapshot.value=repository.exportSnapshot();withContext(Dispatchers.Main){done(fresh.size)}
    }
    fun lookupBarcode(raw:String,done:(Finding,String?)->Unit)=action {
        val code=normalizeBarcode(raw)
        repository.exportSnapshot().findings.find{it.barcode==code}?.let{withContext(Dispatchers.Main){done(it,null)};return@action}
        // The same sources as the diary scanner: own products, the bundled catalog (vitamins included), then Open Food Facts.
        val own=health.foodByBarcode(code)?:az.healthchecker.catalog.CatalogImporter.shared(context).byBarcode(code)
        val label=if(own==null)OfflineBarcodeCatalog.shared(context).lookup(code)else null
        val now=System.currentTimeMillis()
        val kcal=own?.per100g?.kcal?:label?.nutrients?.kcal
        val notes=listOfNotNull(
            own?.supplement?.let{tr("Витамин или БАД · ","Supplement · ")+it.substances.take(4).joinToString(", "){s->s.name}},
            kcal?.takeIf{own?.supplement==null}?.let{
                if(own==null&&label?.basis==NutritionBasis.VOLUME)tr("${plain(it)} ккал на 100 мл","${plain(it)} kcal per 100 ml")
                else tr("${plain(it)} ккал на 100 г","${plain(it)} kcal per 100 g")
            },
        ).joinToString("\n")
        val found=Finding(UUID.randomUUID().toString(),own?.name?:label?.name.orEmpty(),code,
            if(own!=null||label!=null)FindingCategory.FOOD else FindingCategory.OTHER,brand=label?.brand.orEmpty(),notes=notes,createdAt=now,updatedAt=now)
        withContext(Dispatchers.Main){done(found,own?.productPhoto)}
    }
}
