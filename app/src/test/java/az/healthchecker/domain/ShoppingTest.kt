package az.healthchecker.domain
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class ShoppingTest {
    /** Words of [text] laid out from x1 to x2 (picture pixels ×3) on the line at [y], widths by character count. */
    private fun line(text:String,x1:Int,x2:Int,y:Int):List<OcrWord> {
        val parts=text.split(' ').filter{it.isNotEmpty()};val chars=text.length.toDouble()
        var x=x1*3.0;val k=(x2-x1)*3/chars
        return parts.map{p->val w=OcrWord(p,x.toInt(),y*3-18,(x+p.length*k).toInt(),y*3+18);x+= (p.length+1)*k;w}
    }
    /** The layout of a real e-kassa receipt picture (350 px wide), as the recogniser sees it. */
    private fun receipt():List<OcrWord> = listOf(
        line("Object name: BAZARSTORE-M(",60,290,30),line("BAKIXANOV )",130,220,47),
        line("Sale receipt № 51643",100,250,237),
        line("Cashier:",10,60,270),line("Date:",182,212,270),line("06.12.2026",270,338,270),
        line("Time:",182,212,287),line("21:36:56",282,338,287),
        line("Product",11,64,345),line("Quantity",209,266,345),line("Price",270,300,345),line("Total",304,338,345),
        line("BAZARSTORE MARKET T",11,150,366),line("(pc)",176,198,366),line("1",235,241,366),line("0.05",276,298,366),line("0.05",316,338,366),
        line("ORBASI 28X50 SM",11,121,382),line("*VAT: 18%",11,67,399),
        line("LAYS CIPS 70 Q PAPRIKA",11,157,416),line("(pc)",176,198,416),line("1",235,241,416),line("1.59",276,298,416),line("1.59",316,338,416),
        line("*VAT: 18%",11,67,432),
        line("PANTENE SAMPUN 400 M",11,162,450),line("(pc)",176,198,450),line("1",235,241,450),line("5.99",276,298,450),line("5.99",316,338,450),
        line("L QALIN VE MOHKEM",11,135,467),line("*VAT: 18%",11,67,484),
        line("PATRON TUM 100 Q YAQ",11,157,501),line("(pc)",176,198,501),line("1",235,241,501),line("1.45",276,298,501),line("1.45",316,338,501),
        line("UAR ALA",11,66,518),line("*VAT: 18%",11,67,534),
        line("Total",10,43,583),line("9.08",310,338,583),
        line("*VAT 18% = 1.39",10,112,600),line("9.08",310,338,600),
        line("Fiscal ID: 3Te8x9ViBPD5",10,154,914),
    ).flatten()

    @Test fun readsItemsQuantitiesPricesAndTheTotal() {
        val r=parseReceipt(receipt(),1050)
        assertEquals(listOf("BAZARSTORE MARKET TORBASI 28X50 SM","LAYS CIPS 70 Q PAPRIKA","PANTENE SAMPUN 400 ML QALIN VE MOHKEM","PATRON TUM 100 Q YAQUAR ALA"),r.items.map{it.name})
        assertEquals(listOf(0.05,1.59,5.99,1.45),r.items.map{it.total})
        assertEquals(listOf(1.0,1.0,1.0,1.0),r.items.map{it.quantity})
        assertEquals("pc",r.items.first().unit)
        assertEquals(9.08,r.total!!,1e-9);assertTrue(r.consistent)
        assertEquals("2026-12-06",r.date);assertEquals("21:36:56",r.time)
        assertEquals("BAZARSTORE-M(BAKIXANOV)".replace("("," ("),r.store)
    }

    @Test fun guessesCategories() {
        val r=parseReceipt(receipt(),1050)
        assertEquals(listOf(ShopCategory.NON_FOOD,ShopCategory.SWEETS,ShopCategory.NON_FOOD,ShopCategory.SWEETS),r.items.map{it.category})
        assertEquals(ShopCategory.DAIRY,categorize("SUD 3.2% 1 L"))
        assertEquals(ShopCategory.DRINKS,categorize("COCA-COLA 0.5 L"))
        assertEquals(ShopCategory.DRINKS,categorize("SIRAB SU 1.5"))
        assertEquals(ShopCategory.BAKERY,categorize("ÇÖRƏK TENDIR"))
        assertEquals(ShopCategory.FRUIT_VEG,categorize("POMIDOR KG"))
        assertEquals(ShopCategory.MEAT_FISH,categorize("TOYUQ FILE"))
        assertEquals(ShopCategory.GROCERY,categorize("UNKNOWN THING"))
    }

    @Test fun quantityTimesPriceFillsAMissingSum() {
        val words=listOf(line("Product",11,64,100),line("Quantity",209,266,100),line("Price",270,300,100),line("Total",304,338,100),
            line("ALMA QIRMIZI",11,100,120),line("(kg)",176,198,120),line("1.250",232,262,120),line("2.40",276,298,120),
            line("Total",10,43,160),line("3.00",310,338,160)).flatten()
        val r=parseReceipt(words,1050)
        assertEquals(1,r.items.size);assertEquals(3.0,r.items[0].total,1e-9);assertEquals(1.25,r.items[0].quantity,1e-9)
        assertEquals(ShopCategory.FRUIT_VEG,r.items[0].category);assertTrue(r.consistent)
    }

    @Test fun fiscalIdFromLinksAndTypedIds() {
        assertEquals("3Te8x9ViBPD5",receiptFiscalId("https://monitoring.e-kassa.gov.az/#/index?doc=3Te8x9ViBPD5"))
        assertEquals("3Te8x9ViBPD5",receiptFiscalId("  3Te8x9ViBPD5 "))
        assertEquals("ABCDEF123",receiptFiscalId("https://monitoring.e-kassa.gov.az/#/index?doc=ABCDEF123"))
        assertNull(receiptFiscalId("https://example.com/?doc=3Te8x9ViBPD5"))
        assertNull(receiptFiscalId("hello world"))
        assertEquals("https://monitoring.e-kassa.gov.az/pks-monitoring/2.0.0/documents/3Te8x9ViBPD5",receiptImageUrl("3Te8x9ViBPD5"))
    }

    private fun purchase(id:String,date:String,vararg items:PurchaseItem)=Purchase(id,"Shop",date,items.toList(),items.sumOf{it.total},null,null,"${date}T10:00:00Z","UTC")
    private fun item(total:Double,c:ShopCategory)=PurchaseItem("x",1.0,total,total,c)

    @Test fun monthSpendingSeparatesFoodAndBudgetPerDay() {
        val list=listOf(purchase("a","2026-12-01",item(10.0,ShopCategory.DAIRY),item(4.0,ShopCategory.NON_FOOD)),purchase("b","2026-12-05",item(6.0,ShopCategory.DRINKS)),purchase("c","2026-11-30",item(50.0,ShopCategory.GROCERY)))
        val m=monthSpending(list,YearMonth.of(2026,12))
        assertEquals(16.0,m.food,1e-9);assertEquals(4.0,m.other,1e-9);assertEquals(listOf("b","a"),m.purchases.map{it.id})
        assertEquals(listOf(50.0,16.0),spendingTrend(list,YearMonth.of(2026,12),2).map{it.second})
        val b=budgetState(100.0,m.food,LocalDate.of(2026,12,9),YearMonth.of(2026,12))
        assertTrue(b.under);assertEquals(23,b.daysLeft);assertEquals(84.0/23,b.perDay,1e-9)
        assertFalse(budgetState(10.0,16.0,LocalDate.of(2026,12,9),YearMonth.of(2026,12)).under)
    }

    @Test fun packSizeAndGrams() {
        assertEquals(70.0 to false,packSize("LAYS CIPS 70 Q PAPRIKA"))
        assertEquals(500.0 to true,packSize("COCA-COLA 0.5 L"))
        assertEquals(1000.0 to true,packSize("SUD 3.2% 1 L"))
        assertEquals(500.0 to false,packSize("CORAK 500QR"))
        assertEquals(1500.0 to false,packSize("UN 1,5 KQ"))
        assertNull(packSize("SIRAB SU 1.5"));assertNull(packSize("TORBASI 28X50 SM"))
        val chips=PurchaseItem("LAYS CIPS 70 Q PAPRIKA",2.0,1.59,3.18,ShopCategory.SWEETS,"(pc)")
        assertEquals(140.0,purchaseGrams(chips,null)!!,1e-9)
        assertEquals(1250.0,purchaseGrams(PurchaseItem("ALMA QIRMIZI",1.25,2.4,3.0,ShopCategory.FRUIT_VEG,"(kg)"),null)!!,1e-9)
        assertEquals(520.0,purchaseGrams(PurchaseItem("COCA-COLA 0.5 L",1.0,1.0,1.0,ShopCategory.DRINKS),1.04)!!,1e-9)
        assertNull(purchaseGrams(PurchaseItem("CORAK TENDIR",1.0,1.0,1.0,ShopCategory.BAKERY),null))
    }

    @Test fun linkedFoodGivesCalories() {
        val chips=Food("store:1","Чипсы Lay's паприка",per100g=Nutrients(kcal=536.0))
        val item=PurchaseItem("LAYS CIPS 70 Q PAPRIKA",2.0,1.59,3.18,ShopCategory.SWEETS,"(pc)").withFood(chips)
        assertEquals("store:1",item.foodId);assertEquals(140.0,item.grams!!,1e-9);assertEquals(750.4,item.kcal!!,1e-9)
        val bread=PurchaseItem("CORAK TENDIR",1.0,0.6,0.6,ShopCategory.BAKERY).withFood(Food("b","Хлеб",per100g=Nutrients(kcal=250.0)))
        assertNull(bread.kcal);assertEquals(250.0,bread.kcal100!!,1e-9)
        val bag=PurchaseItem("TORBASI",1.0,0.05,0.05,ShopCategory.NON_FOOD)
        val e=purchaseEnergy(listOf(item,bread,bag))
        assertEquals(750.4,e.kcal,1e-9);assertEquals(1,e.counted);assertEquals(2,e.foodItems)
        val unlinked=item.withFood(null);assertNull(unlinked.foodId);assertNull(unlinked.kcal)
        validatePurchase(Purchase("p","s","2026-12-09",listOf(item,bread),3.78,instant="2026-12-09T10:00:00Z",zoneId="Asia/Baku"))
    }
}
