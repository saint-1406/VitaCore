package az.healthchecker.domain
import org.junit.Assert.*
import org.junit.Test

class StreaksTest {
    private fun days(vararg d:String)=d.toSet()

    @Test fun todayNotLoggedYetKeepsTheStreakFromYesterday() {
        val s=streakOf(days("2026-12-06","2026-12-07","2026-12-08"),"2026-12-09")
        assertEquals(3,s.current);assertFalse(s.todayDone)
        assertEquals(3,s.reached);assertEquals(7,s.next);assertEquals(4,s.toNext)
    }

    @Test fun aMissedDayEndsTheStreakButTheBestRunStays() {
        val s=streakOf(days("2026-11-01","2026-11-02","2026-11-03","2026-11-04","2026-12-08","2026-12-09"),"2026-12-09")
        assertEquals(2,s.current);assertTrue(s.todayDone);assertEquals(4,s.best)
        assertEquals(0,s.reached);assertEquals(3,s.next)
        assertEquals(0f,streakOf(days("2026-12-01"),"2026-12-09").current.toFloat(),0f)
    }

    @Test fun theWeekRunsFromMondayAndFutureDatesDoNotCount() {
        val s=streakOf(days("2026-12-07","2026-12-09","2026-12-12"),"2026-12-09")
        assertEquals("2026-12-07",s.week.first().first);assertEquals("2026-12-13",s.week.last().first)
        assertEquals(listOf(true,false,true,false,false,true,false),s.week.map{it.second})
        assertEquals(1,s.best)
    }

    @Test fun progressBetweenMilestones() {
        val d=(0L..64L).map{java.time.LocalDate.parse("2026-12-09").minusDays(it).toString()}.toSet()
        val s=streakOf(d,"2026-12-09")
        assertEquals(65,s.current);assertEquals(60,s.reached);assertEquals(100,s.next);assertEquals(35,s.toNext)
        assertEquals(5f/40f,s.progress,1e-6f)
    }

    @Test fun achievementsCountDaysOnceAndUnlockAtTheTarget() {
        val n=Nutrients(100.0,10.0,1.0,10.0)
        fun e(id:String,date:String,water:Double=0.0)=DiaryEntry(id,"f",id,Quantity(100.0,Measure.GRAMS),100.0,if(water>0)Nutrients() else n,water,"${date}T10:00:00Z","UTC",date)
        val snap=UserSnapshot(entries=listOf(e("a","2026-12-08"),e("b","2026-12-08"),e("c","2026-12-09"),e("w","2026-12-09",2500.0)))
        val a=snap.achievements("2026-12-09").associateBy{it.id}
        assertTrue(a.getValue("food-1").unlocked)
        assertEquals(2,a.getValue("food-10").value)
        assertEquals(1,a.getValue("water-3").value)
        assertFalse(a.getValue("workout-1").unlocked)
    }
}
