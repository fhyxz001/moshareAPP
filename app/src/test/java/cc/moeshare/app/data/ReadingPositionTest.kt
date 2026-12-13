package cc.moeshare.app.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadingPositionTest {
    private val position = ReadingPosition(3, "900", "22楼")

    private fun post(pid: String, label: String) = PostFloor(
        pid = pid, author = "", uid = "", avatarUrl = "", level = "", floorLabel = label,
        postTime = "", contentHtml = "", plainText = "", images = emptyList(), resourceLinks = emptyList()
    )

    @Test fun positionSurvivesJsonRoundTrip() {
        assertEquals(position, JSONObject(position.toJson().toString()).toReadingPosition())
    }

    @Test fun missingOrInvalidProgressIsIgnored() {
        assertNull(JSONObject().toReadingPosition())
        assertNull(position.toJson().put("page", 0).toReadingPosition())
        assertNull(position.toJson().put("pid", " ").toReadingPosition())
    }

    @Test fun stableIdWinsOverRenumberedFloor() {
        assertEquals(1, position.resolveIndex(listOf(post("899", "22楼"), post("900", "23楼"))))
    }

    @Test fun deletedPostFallsBackToLabelOrPageTop() {
        assertEquals(0, position.resolveIndex(listOf(post("901", "22楼"))))
        assertNull(position.resolveIndex(listOf(post("902", "24楼"))))
        assertNull(position.resolveIndex(emptyList()))
    }
}
