package az.healthchecker.domain
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class MascotTalkTest {
    @After fun reset(){Lang.current=AppLanguage.RU}
    private fun mood(hour:Int=10,kcal:Double=0.0,entries:Int=0,water:Double=0.0,steps:Int=0,streak:Int=0)=
        MascotMood(LocalDate.parse("2026-12-11"),hour,entries,kcal,2000.0,waterMl=water,waterGoal=2000.0,steps=steps,streak=streak,todayDone=true)

    @Test fun thereAreManyDistinctLinesInBothLanguages() {
        val ru=mascotGeneral().map{it.text}
        assertTrue(ru.size>=120);assertEquals(ru.size,ru.toSet().size)
        Lang.current=AppLanguage.EN
        val en=mascotGeneral().map{it.text}
        assertEquals(ru.size,en.toSet().size)
        assertTrue(en.none{t->t.any{it in 'а'..'я'}})
    }

    @Test fun statusAndMomentLinesFollowTheDay() {
        assertTrue(mascotStatus(mood(kcal=2000.0,entries=3)).happy)
        val s=mascotSituation(mood(hour=13,steps=12000,streak=8,water=2000.0)).map{it.text}
        assertTrue(s.any{"обед" in it});assertTrue(s.any{"12000" in it});assertTrue(s.any{"8 дней" in it});assertTrue(s.any{"Вода на сегодня" in it})
        // Friday 11 December: Friday, winter and the New Year lines.
        assertTrue(s.any{"Пятница" in it});assertTrue(s.any{"Зима" in it})
    }

    @Test fun tapsWalkThroughDifferentLines() {
        val m=mood();val sit=mascotSituation(m);val lines=listOf(mascotStatus(m))+sit+mascotGeneral()
        val first=pickMascotLine(lines,sit.size,0,42L)
        assertTrue(first==lines[0]||first in sit)
        val next=(1..30).map{pickMascotLine(lines,sit.size,it,42L)}
        assertEquals(30,next.toSet().size)
    }
}
