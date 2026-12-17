package az.healthchecker.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import az.healthchecker.domain.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.UUID

@RunWith(RobolectricTestRunner::class) @Config(sdk=[34])
class RecapSnapshotsTest {
    @Test fun recapReadsSavedFindingsAndPlacesWithoutRequiringABackup() = runBlocking {
        val context=ApplicationProvider.getApplicationContext<Context>()
        val name="recap-${UUID.randomUUID()}.db"
        val health=HealthRepository(context,name)
        val explore=ExploreRepository(context,name)
        val timestamp=Instant.parse("2025-06-01T10:00:00Z").toEpochMilli()
        explore.saveFinding(Finding(UUID.randomUUID().toString(),"Saved find",createdAt=timestamp,updatedAt=timestamp))
        explore.savePlace(SavedPlace(UUID.randomUUID().toString(),"Saved place",GeoPoint(40.0,49.0),createdAt=timestamp))
        val snapshot=health.recapSnapshots.first()
        val review=snapshot.yearReview(2025,ZoneOffset.UTC)
        assertEquals(1,review.findings)
        assertEquals(1,review.places)
        assertTrue(snapshot.reviewYears(LocalDate.parse("2026-12-16"),ZoneOffset.UTC).contains(2025))
        // Normal diary snapshots stay light: the map data is only joined for the recap.
        assertNull(health.snapshots.first().explore)
    }
}
