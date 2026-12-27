package com.focusguard

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(org.robolectric.RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class BlockMediaTest {
    private val app = RuntimeEnvironment.getApplication()

    private fun png(name: String = "a.png") = File(app.cacheDir, name).also { f ->
        f.outputStream().use { Bitmap.createBitmap(40, 30, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun views(v: View): List<View> =
        listOf(v) + if (v is ViewGroup) (0 until v.childCount).flatMap { views(v.getChildAt(it)) } else emptyList()

    private fun blockScreen(): List<View> {
        val i = Intent(app, BlockActivity::class.java).putExtra(BlockActivity.EXTRA_REASON, BlockActivity.REASON_SCROLL)
        return views(Robolectric.buildActivity(BlockActivity::class.java, i).setup().get().window.decorView)
    }

    private fun shownTexts(views: List<View>) = views.filterIsInstance<TextView>().map { it.text.toString() }
    private fun picture(views: List<View>) = views.filterIsInstance<ImageView>().first { it.tag == "picture" }

    @Test fun byDefaultAQuoteIsShownAndNoPicture() {
        val v = blockScreen()
        assertTrue(shownTexts(v).any { it in Quotes.ALL })
        assertEquals(View.GONE, picture(v).visibility)
    }

    @Test fun yourOwnLineReplacesTheQuotes() {
        BlockMedia.setLines(app, setOf("Call mum."))
        val shown = shownTexts(blockScreen())
        assertTrue("Call mum." in shown)
        assertFalse(shown.any { it in Quotes.ALL })
    }

    @Test fun addedPictureIsShownOnTheBlockScreen() {
        assertTrue(BlockMedia.add(app, Uri.fromFile(png())))
        val p = picture(blockScreen())
        assertEquals(View.VISIBLE, p.visibility)
        assertTrue(p.drawable != null)
    }

    @Test fun aFileThatIsNotAPictureIsRefused() {
        val text = File(app.cacheDir, "note.txt").apply { writeText("hello") }
        assertFalse(BlockMedia.add(app, Uri.fromFile(text)))
        assertTrue(BlockMedia.pictures(app).isEmpty())
        assertTrue(BlockMedia.dir(app).list()!!.isEmpty()) // no leftover copy
    }

    @Test fun aMissingSourceDoesNotCrash() =
        assertFalse(BlockMedia.add(app, Uri.fromFile(File(app.cacheDir, "gone.png"))))

    // A copy that was damaged later must not break blocking.
    @Test fun aDamagedPictureFallsBackToTheNormalScreen() {
        File(BlockMedia.dir(app), "bad").writeText("not an image")
        assertEquals(View.GONE, picture(blockScreen()).visibility)
    }
}
