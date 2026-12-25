package by.bmk

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.usb.UsbAccessory
import android.hardware.usb.UsbManager
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.button.MaterialButton
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import by.bmk.aa.AaTlsReceiver
import by.bmk.aa.AaSessionProbe
import by.bmk.aa.AaVersionProbe
import by.bmk.accessibility.HeadUnitServerLauncher
import by.bmk.connection.ConnectionPhase
import by.bmk.connection.ConnectionSnapshot
import by.bmk.connection.ConnectionStateHolder
import by.bmk.diagnostics.ConnectionDiagnosticsActivity
import by.bmk.diagnostics.DiagnosticLogger
import by.bmk.onboarding.OnboardingActivity
import by.bmk.service.UsbLinkForegroundService
import by.bmk.settings.SettingsActivity
import by.bmk.update.UpdateChecker

/**
 * Main phone screen: dark crimson theme with a green Developer Tools block.
 * All cards map to the same actions as before -- only the presentation changed.
 * The Android Auto head-unit rendering and wire protocol are untouched.
 */
class MainActivity : Activity() {

    companion object {
        private const val TAG = "MainActivity"
        private const val PREF_ONBOARDING_SHOWN = "onboarding_shown"

        private const val BG = "#070707"
        private const val WHITE = "#F5F5F5"
        private const val MUTED = "#A5A5AA"
        private const val MAROON = "#300109"
        private const val MAROON_BORDER = "#A5011A"
        private const val MAROON_ICON = "#A5011A"
        private const val RED_BUTTON = "#D81E35"
        private const val CARD_BG = "#131313"
        private const val CARD_BORDER = "#2C2C2C"
        private const val GREEN_BG_START = "#0E3715"
        private const val GREEN_BG_END = "#153220"
        private const val GREEN_BRIGHT = "#3DDB64"
        private const val GREEN_TEXT = "#40D060"
        private const val GREEN_PALE = "#C8E6CE"
        private const val GREEN_BUTTON_TEXT = "#07210D"
        private const val SUBTITLE_MAROON = "#C2A9AE"
        private const val USB_GREEN = "#3DDB64"
        private const val USB_AMBER = "#FFC857"
        private const val USB_RED = "#FF4D5A"
    }

    private var updateBadge: TextView? = null
    private var usbStatusView: TextView? = null
    private var usbLampView: View? = null
    private val updateStateListener: (Boolean) -> Unit = { available ->
        updateBadge?.visibility = if (available) View.VISIBLE else View.GONE
    }
    private val connectionStateListener: (ConnectionSnapshot) -> Unit = { snapshot ->
        runOnUiThread { renderUsbStatus(snapshot) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        Log.i(TAG, "onCreate: launch intent action=${intent?.action} extras=${intent?.extras}")
        by.bmk.diagnostics.CrashMarker.consumeLastCrash(this)?.let { summary ->
            Toast.makeText(this, "Restarted after a crash: $summary", Toast.LENGTH_LONG).show()
        }
        render()
        UpdateChecker.addStateListener(updateStateListener)
        ConnectionStateHolder.addListener(connectionStateListener)
        UpdateChecker.checkIfDue(this)
        maybeShowOnboarding()
        maybeAutoStartOnAttach(intent)
        maybeStartAaTls(intent)
        if (intent?.action != UsbManager.ACTION_USB_ACCESSORY_ATTACHED &&
            checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            // The car asks the phone for GPS (its own nav/clock), plus weather on the home screen.
            requestPermissions(arrayOf(
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.ACCESS_COARSE_LOCATION,
            ), 8)
        }
    }

    override fun onDestroy() {
        UpdateChecker.removeStateListener(updateStateListener)
        ConnectionStateHolder.removeListener(connectionStateListener)
        super.onDestroy()
    }

    /**
     * Auto-starts the ADB handshake probe, but ONLY when this Activity was
     * actually launched by the USB_ACCESSORY_ATTACHED intent -- i.e. only
     * when the user picked ExitB3k in Android's resolver chooser. This is
     * the fix for the previous attempt (claude/roadmap.md): wiring this to
     * UsbAttachReceiver instead fired on EVERY attach regardless of which
     * app was chosen, racing against CarbitLink even when CarbitLink was
     * picked. MainActivity only ever gets this intent when ExitB3k is the
     * one chosen, so there's no race with CarbitLink anymore.
     */
    /**
     * Debug-build-only headless entry point for the AA TLS receiver, so it can
     * be driven over adb rather than by tapping Developer Tools:
     *
     *   adb shell am start -n by.bmk/.MainActivity --es aa_tls start \
     *       [--es aa_mode dial|listen] [--es aa_role server|client|auto] \
     *       [--ei aa_port 5277] [--es aa_host 127.0.0.1]
     *
     *   adb shell am start -n by.bmk/.MainActivity --es aa_tls stop
     *
     * Refuses to do anything outside a debuggable build, so a release APK
     * can't be poked into opening a listener from the shell.
     */
    private fun maybeStartAaTls(intent: Intent?) {
        val probe = intent?.getStringExtra("aa_probe")
        if (probe != null) {
            if ((applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) {
                when (probe) {
                    "stop" -> { AaVersionProbe.active?.stop(); AaSessionProbe.active?.stop() }
                    "session" -> if (AaSessionProbe.active == null) {
                        val cfg = AaSessionProbe.Config(
                            versionMajor = intent.getIntExtra("aa_vmajor", -1).takeIf { it >= 0 },
                            versionMinor = intent.getIntExtra("aa_vminor", -1).takeIf { it >= 0 },
                        )
                        AaSessionProbe(this, cfg).start()
                    }
                    else -> if (AaVersionProbe.active == null) AaVersionProbe(this).start()
                }
            }
            return
        }

        val op = intent?.getStringExtra("aa_tls") ?: return
        val debuggable = (applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0
        if (!debuggable) {
            Log.w(TAG, "aa_tls='$op' ignored: not a debuggable build")
            return
        }

        if (op == "stop") {
            Log.i(TAG, "aa_tls: stopping receiver")
            AaTlsReceiver.active?.stop()
            Toast.makeText(this, "AA TLS receiver stopped", Toast.LENGTH_SHORT).show()
            return
        }

        if (AaTlsReceiver.active != null) {
            Log.w(TAG, "aa_tls: receiver already running, ignoring '$op'")
            Toast.makeText(this, "AA TLS receiver already running", Toast.LENGTH_SHORT).show()
            return
        }

        val mode = when (intent.getStringExtra("aa_mode")?.lowercase()) {
            "listen" -> AaTlsReceiver.Mode.LISTEN
            else -> AaTlsReceiver.Mode.DIAL
        }
        val role = when (intent.getStringExtra("aa_role")?.lowercase()) {
            "server" -> AaTlsReceiver.TlsRole.SERVER
            "client" -> AaTlsReceiver.TlsRole.CLIENT
            else -> AaTlsReceiver.TlsRole.AUTO
        }
        val config = AaTlsReceiver.Config(
            mode = mode,
            host = intent.getStringExtra("aa_host") ?: "127.0.0.1",
            port = intent.getIntExtra("aa_port", 5277),
            tlsRole = role,
        )
        Log.i(TAG, "aa_tls: starting receiver $config")
        AaTlsReceiver(this, config).start()
        Toast.makeText(this, "AA TLS receiver: ${mode.name}/${role.name}", Toast.LENGTH_SHORT).show()
    }

    private fun maybeAutoStartOnAttach(intent: Intent?) {
        if (intent?.action != UsbManager.ACTION_USB_ACCESSORY_ATTACHED) return
        @Suppress("DEPRECATION")
        val accessory = intent.getParcelableExtra<UsbAccessory>(UsbManager.EXTRA_ACCESSORY) ?: return
        Log.i(TAG, "maybeAutoStartOnAttach: launched via attach intent, starting car session")
        val serviceIntent = Intent(this, UsbLinkForegroundService::class.java)
            .setAction(UsbLinkForegroundService.ACTION_START_SESSION)
            .putExtra(UsbManager.EXTRA_ACCESSORY, accessory)
        startForegroundService(serviceIntent)
    }

    // When the app is already running, picking it in the USB chooser delivers
    // the attach intent here instead of onCreate.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        Log.i(TAG, "onNewIntent: action=${intent.action}")
        maybeAutoStartOnAttach(intent)
        maybeStartAaTls(intent)
    }

    private fun maybeShowOnboarding() {
        val prefs = getPreferences(MODE_PRIVATE)
        if (prefs.getBoolean(PREF_ONBOARDING_SHOWN, false)) return
        prefs.edit().putBoolean(PREF_ONBOARDING_SHOWN, true).apply()
        startActivity(Intent(this, OnboardingActivity::class.java))
    }

    override fun onResume() {
        super.onResume()
        render() // keeps the status line fresh without a dedicated observer here
    }

    private fun render() {
        val pad = dp(18)
        val root = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor(BG))
            setPadding(pad, 0, pad, dp(20))
        }

        // Header: brand + status on the left, translucent app logo watermark on the right.
        root.addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, dp(16))
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(textView("●Ꭼ𝚇𝙸Ͳ•Ᏼ៣Ꮶ●", 25f, WHITE, true))
                addView(LinearLayout(this@MainActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(0, dp(4), 0, 0)
                    addView(View(this@MainActivity).apply {
                        layoutParams = LinearLayout.LayoutParams(dp(9), dp(9)).apply {
                            rightMargin = dp(6)
                        }
                        background = statusLamp(ConnectionStateHolder.snapshot.phase)
                        contentDescription = "USB connection status"
                        usbLampView = this
                    })
                    addView(textView("", 14f, MUTED).apply {
                        usbStatusView = this
                    })
                })
            })
            // Official clean logo as a subtle, non-interactive watermark (same as before).
            addView(ImageView(this@MainActivity).apply {
                setImageResource(R.drawable.brand_logo_b)
                scaleType = ImageView.ScaleType.FIT_CENTER
                alpha = 0.17f
                isClickable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            }, LinearLayout.LayoutParams(dp(64), dp(64)))
        })
        renderUsbStatus(ConnectionStateHolder.snapshot)

        // Main full-width Start Server card.
        root.addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(MAROON, MAROON_BORDER, 14)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(16) }
            isClickable = true
            setOnClickListener { HeadUnitServerLauncher.start(this@MainActivity) }

            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(iconOval("📶"))
                addView(textView("Start Head Unit Server", 20f, WHITE, true).apply {
                    setPadding(dp(10), 0, 0, 0)
                })
            })
            addView(textView("Tap to initialize connection with vehicle display", 13f, SUBTITLE_MAROON).apply {
                setPadding(dp(48), dp(4), 0, dp(12))
            })
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(textView("Tap to start", 14f, WHITE).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                addView(actionButton("START SERVER", RED_BUTTON, WHITE, true, dp(140), 13f).apply {
                    setOnClickListener { HeadUnitServerLauncher.start(this@MainActivity) }
                })
            })
        })

        // 2x2 grid of configuration cards.
        root.addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
            val badge = updateBadge()
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                addView(infoCard("📝", "Setup Checklist", "Verify configuration & requirements") {
                    open(OnboardingActivity::class.java)
                }, cellParams())
                addView(infoCard("📊", "Connection Diagnostics", "Test signal, latency & network") {
                    open(ConnectionDiagnosticsActivity::class.java)
                }, cellParams())
            })
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                setPadding(0, dp(12), 0, 0)
                addView(infoCard("⚙️", "Settings", "App preferences & server configuration") {
                    open(SettingsActivity::class.java)
                }, cellParams())
                addView(infoCard("📲", "Check for Updates", "Version check & firmware updates", badge) {
                    UpdateChecker.checkNow(this@MainActivity, manual = true)
                }, cellParams())
            })
        })

        // MORE section label.
        root.addView(textView("MORE", 13f, MUTED, true).apply {
            setPadding(0, dp(18), 0, dp(10))
        })

        // Green Developer Tools card -- informational only; only the two buttons act.
        root.addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor(GREEN_BG_START), Color.parseColor(GREEN_BG_END)),
            ).apply {
                cornerRadius = dp(14).toFloat()
                setStroke(dp(1), Color.parseColor(GREEN_BRIGHT))
            }
            setPadding(dp(14), dp(14), dp(14), dp(14))
            isClickable = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )

            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(textView("📬", 18f, GREEN_BRIGHT, true))
                addView(textView("Developer Tools", 17f, WHITE, true).apply {
                    setPadding(dp(8), 0, 0, 0)
                })
            })
            addView(textView(
                "If the application crashes, do not unplug the USB cable before sending the " +
                    "Export Log to ●Ꭼ𝚇𝙸Ͳ•Ᏼ៣Ꮶ● so that improvements can be made.",
                13f, GREEN_PALE,
            ).apply { setPadding(0, dp(8), 0, dp(12)) })
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_HORIZONTAL
                addView(actionButton("Save Log To\nDownload", GREEN_BRIGHT, GREEN_BUTTON_TEXT, textSizeSp = 13f).apply {
                    setOnClickListener { saveLogToDownloads() }
                })
                addView(actionButton("Export\nLog", GREEN_BRIGHT, GREEN_BUTTON_TEXT, textSizeSp = 13f).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { leftMargin = dp(10) }
                    setOnClickListener { exportLogToWhatsApp() }
                })
            })
        })

        // Green centered brand credit.
        root.addView(textView("𝙱𝚢-𝙱𝚖𝙺 (𝙱𝚛𝚊𝚍𝚎𝚛𝙼𝚒𝚎𝙺𝚞𝚛𝚊)", 14f, GREEN_TEXT).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(8))
        })

        val frame = FrameLayout(this)
        frame.setBackgroundColor(Color.parseColor(BG))
        frame.addView(
            ScrollView(this@MainActivity).apply {
                isFillViewport = true
                setBackgroundColor(Color.parseColor(BG))
                addView(root, ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                ))
            },
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        ViewCompat.setOnApplyWindowInsetsListener(frame) { _, windowInsets ->
            val insets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout(),
            )
            root.setPadding(pad, insets.top, pad, insets.bottom + dp(20))
            windowInsets
        }
        by.bmk.diagnostics.PerfStats.attachHud(this, frame)
        setContentView(frame)
        WindowCompat.getInsetsController(window, frame).isAppearanceLightStatusBars = false
        WindowCompat.getInsetsController(window, frame).isAppearanceLightNavigationBars = false
        ViewCompat.requestApplyInsets(frame)
    }

    private fun updateBadge() = textView("UPDATE", 11f, GREEN_BRIGHT, true).apply {
        background = rounded(GREEN_BG_END, GREEN_BRIGHT, 6)
        setPadding(dp(7), dp(3), dp(7), dp(3))
        visibility = if (UpdateChecker.isUpdateAvailable(this@MainActivity)) View.VISIBLE else View.GONE
        updateBadge = this
    }

    private fun cellParams() = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
        rightMargin = dp(6)
        leftMargin = dp(6)
    }

    private fun iconOval(symbol: String): TextView = textView(symbol, 20f, WHITE, true).apply {
        gravity = Gravity.CENTER
        layoutParams = LinearLayout.LayoutParams(dp(34), dp(34))
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(MAROON_ICON))
        }
    }

    private fun infoCard(
        icon: String, title: String, subtitle: String, badge: TextView? = null, onClick: () -> Unit,
    ): View {
        val content = LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            addView(iconOval(icon))
            addView(LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(textView(title, 15f, WHITE, true).apply {
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    setPadding(dp(8), dp(6), 0, 0)
                })
                if (badge != null) addView(badge)
            })
            addView(textView(subtitle, 12f, MUTED).apply { setPadding(dp(8), dp(4), 0, 0) })
        }
        return LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.HORIZONTAL
            background = rounded(CARD_BG, CARD_BORDER, 12)
            setPadding(dp(8), dp(12), dp(10), dp(12))
            minimumHeight = dp(104)
            isClickable = true
            setOnClickListener { onClick() }
            addView(View(this@MainActivity).apply {
                layoutParams = LinearLayout.LayoutParams(dp(3), ViewGroup.LayoutParams.MATCH_PARENT).apply {
                    rightMargin = dp(4)
                }
                setBackgroundColor(Color.parseColor(MAROON_ICON))
            })
            addView(content)
        }
    }

    private fun textView(text: String, sizeSp: Float, color: String, bold: Boolean = false) =
        TextView(this@MainActivity).apply {
            this.text = text
            setTextSize(TypedValue.COMPLEX_UNIT_SP, responsiveSp(sizeSp))
            setTextColor(Color.parseColor(color))
            if (bold) paint.isFakeBoldText = true
        }

    private fun responsiveSp(sizeSp: Float): Float {
        val widthDp = resources.configuration.screenWidthDp
        val scale = if (widthDp < 360) (widthDp / 360f).coerceAtLeast(0.88f) else 1f
        return sizeSp * scale
    }

    private fun statusLamp(phase: ConnectionPhase) = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(Color.parseColor(usbStatusColor(phase)))
    }

    private fun renderUsbStatus(snapshot: ConnectionSnapshot) {
        usbStatusView?.text =
            "USB: ${snapshot.phase.name.lowercase().replaceFirstChar { it.uppercase() }}"
        usbLampView?.background = statusLamp(snapshot.phase)
        usbLampView?.contentDescription = "USB ${snapshot.phase.name.lowercase()}"
    }

    private fun usbStatusColor(phase: ConnectionPhase): String = when (phase) {
        ConnectionPhase.ATTACHED, ConnectionPhase.SNIFFING, ConnectionPhase.RECONNECTING -> USB_AMBER
        ConnectionPhase.STREAMING -> USB_GREEN
        ConnectionPhase.ERROR -> USB_RED
        ConnectionPhase.DISCONNECTED -> MUTED
    }

    private fun rounded(fill: String, stroke: String, radiusDp: Int) = GradientDrawable().apply {
        setColor(Color.parseColor(fill))
        cornerRadius = dp(radiusDp).toFloat()
        setStroke(dp(1), Color.parseColor(stroke))
    }

    private fun actionButton(
        label: String,
        fill: String,
        textColor: String,
        allCaps: Boolean = false,
        minWidthDp: Int = 0,
        textSizeSp: Float = 13f,
    ) = MaterialButton(this).apply {
        text = label
        isAllCaps = allCaps
        textSize = responsiveSp(textSizeSp)
        minWidth = dp(minWidthDp)
        cornerRadius = dp(10)
        setPadding(dp(10), dp(4), dp(10), dp(4))
        setBackgroundColor(Color.parseColor(fill))
        setTextColor(Color.parseColor(textColor))
        elevation = dp(3).toFloat()
    }

    /** Same implementation as Developer Tools' "Save log to Downloads". */
    private fun saveLogToDownloads() {
        val logger = DiagnosticLogger(this, "app")
        val file = logger.latestLogFile()
        if (!file.exists() || file.length() == 0L) {
            Toast.makeText(this, "No logs yet", Toast.LENGTH_LONG).show()
            return
        }
        val name = logger.saveToDownloads(file)
        Toast.makeText(
            this,
            if (name != null) "Saved $name to Downloads" else "Save failed",
            Toast.LENGTH_LONG,
        ).show()
    }

    /**
     * Same log attachment as Developer Tools' "Export latest log", but opened
     * directly in WhatsApp so the user only has to pick the chat and tap Send.
     * Falls back to WhatsApp Business, then to the normal share sheet.
     */
    private fun exportLogToWhatsApp() {
        val logger = DiagnosticLogger(this, "app")
        val file = logger.latestLogFile()
        if (!file.exists() || file.length() == 0L) {
            Toast.makeText(this, "No logs yet", Toast.LENGTH_LONG).show()
            return
        }
        val base = logger.shareFileIntent(file).putExtra(Intent.EXTRA_TEXT, "ExitB3k log")
        for (pkg in listOf("com.whatsapp", "com.whatsapp.w4b")) {
            val intent = Intent(base).setPackage(pkg)
            if (runCatching { startActivity(intent) }.isSuccess) return
        }
        startActivity(Intent.createChooser(base, "Share ExitB3k logs"))
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun open(activity: Class<*>) {
        startActivity(Intent(this, activity))
    }
}
