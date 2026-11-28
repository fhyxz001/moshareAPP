package cc.moeshare.app.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import cc.moeshare.app.databinding.ActivityImageViewerBinding
import coil.load

class ImageViewerActivity : AppCompatActivity() {

    companion object {
        private const val EXTRA_URL = "extra_url"
        fun open(ctx: Context, url: String) {
            ctx.startActivity(Intent(ctx, ImageViewerActivity::class.java).putExtra(EXTRA_URL, url))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val b = ActivityImageViewerBinding.inflate(layoutInflater)
        setContentView(b.root)

        val url = intent.getStringExtra(EXTRA_URL).orEmpty()
        b.ivFullImage.load(url) { crossfade(true) }
        b.btnClose.setOnClickListener { finish() }
        b.ivFullImage.setOnClickListener { finish() }
    }
}
