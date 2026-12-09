package az.healthchecker.catalog
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import az.healthchecker.domain.Food
import az.healthchecker.domain.Nutrients
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
@RunWith(RobolectricTestRunner::class) @Config(sdk=[34])
class ReceiptMatchTest {
    private val catalog by lazy{CatalogImporter(ApplicationProvider.getApplicationContext<Context>())}
    private fun id(name:String,custom:List<Food> = emptyList())=catalog.matchReceipt(name,custom)?.id

    @Test fun brandedLinesFindTheStoreProduct() {
        assertEquals("store:04760087904122",id("ATENA AYRAN 180 ML"))
        assertEquals("store:04690388120917",id("LAYS CIPS 70 Q PAPRIKA"))
        assertEquals("store:03083680015394",id("BONDUELLE SIRIN QARGIDALI 212 Q TNK"))
        assertEquals("local:drink-coca-cola",id("COCA-COLA 0.5 L"))
        assertTrue(id("KETCUP HEINZ 350 Q")!!.startsWith("store:"))
    }
    @Test fun plainAzerbaijaniWordsFindTheRawFood() {
        assertEquals("usda:170457",id("POMIDOR KG"));assertEquals("usda:171077",id("TOYUQ FILE"))
        assertEquals("usda:171287",id("YUMURTA 10 ED"));assertEquals("usda:170026",id("KARTOF KQ"))
        assertEquals("usda:174924",id("ÇÖRƏK TƏNDİR"));assertEquals("usda:171688",id("ALMA QIRMIZI"))
        assertEquals("usda:173647",id("SIRAB SU 1.5"));assertEquals("usda:169736",id("MAKARON MAKFA 450 Q"))
        assertEquals("usda:173944",id("BANAN"))
    }
    @Test fun unknownLinesStayUnlinked() {
        assertNull(id("PATRON TUM 100 Q YAQUAR ALA"));assertNull(id("PANTENE SAMPUN 400 ML"));assertNull(id("123 456"))
    }
    @Test fun theUsersOwnFoodWins() {
        val own=Food("custom:1","Xiyar turşusu nənəmin",aliases=listOf("NENEM XIYAR TURSUSU"),per100g=Nutrients(kcal=20.0))
        assertEquals("custom:1",id("NENEM XIYAR TURSUSU 680 Q",listOf(own)))
    }
}
