package by.bmk.video

import android.app.Presentation
import android.content.Context
import android.graphics.Color
import android.graphics.SurfaceTexture
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.Surface
import android.view.TextureView
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView

/**
 * Car-side view while mirroring: a Home bar on the left and the phone screen,
 * letterboxed to the phone's aspect ratio. Touch replay onto the phone used
 * to need an accessibility service; that was removed so banking apps stopped
 * flagging ExitB3k. AA touch still goes through the AA protocol itself.
 */
class MirrorPresentation(
    context: Context,
    display: Display,
    private val phoneWidth: Int,
    private val phoneHeight: Int,
    private val onBack: () -> Unit,
    private val onExit: () -> Unit,
    private val onSurface: (Surface?) -> Unit,
) : Presentation(context, display) {

    private var surface: Surface? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = FrameLayout(context).apply { setBackgroundColor(Color.BLACK) }
        val area = FrameLayout(context)
        val texture = TextureView(context)
        texture.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                st.setDefaultBufferSize(phoneWidth, phoneHeight)
                surface = Surface(st).also(onSurface)
            }
            override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
            override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                onSurface(null)
                surface?.release()
                surface = null
                return true
            }
            override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
        }
        area.addView(texture, FrameLayout.LayoutParams(0, 0, Gravity.CENTER))
        // Fit the phone's aspect ratio inside whatever space is left.
        area.addOnLayoutChangeListener { _, l, t, r, b, _, _, _, _ ->
            val aw = r - l
            val ah = b - t
            if (aw <= 0 || ah <= 0) return@addOnLayoutChangeListener
            val scale = minOf(aw.toFloat() / phoneWidth, ah.toFloat() / phoneHeight)
            val w = (phoneWidth * scale).toInt()
            val h = (phoneHeight * scale).toInt()
            val lp = texture.layoutParams as FrameLayout.LayoutParams
            if (lp.width != w || lp.height != h) {
                lp.width = w
                lp.height = h
                texture.post { texture.layoutParams = lp }
            }
        }
        root.addView(area, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        // Small home button: one tap exits mirror back to ExitB3k's own
        // home screen -- used to be tap=phone-Back/hold=exit, which made
        // the actual way out of mirror undiscoverable (same lesson as
        // AaCarPresentation's equivalent button).
        root.addView(TextView(context).apply {
            text = "‹"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            typeface = Typeface.DEFAULT_BOLD
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(200, 31, 42, 48))
            }
            isClickable = true
            setOnClickListener { onExit() }
        }, FrameLayout.LayoutParams(dp(52), dp(52), Gravity.TOP or Gravity.START).apply {
            setMargins(dp(12), dp(12), 0, 0)
        })
        by.bmk.diagnostics.PerfStats.attachHud(context, root)
        setContentView(root)
    }

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics,
    ).toInt()
}
