package ir.tamasyar.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.telecom.Call
import android.telecom.InCallService
import android.telephony.SmsMessage
import android.app.Service
import android.os.IBinder
import android.net.Uri

class SmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return
        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        val sender = messages.firstOrNull()?.originatingAddress ?: "نامشخص"
        val body = messages.joinToString("") { it.messageBody ?: "" }
        Database(context).logMessage(sender, body, "ورودی")
    }
}

class TamasInCallService : InCallService() {
    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        ActiveCall.call = call
        val number = call.details.handle?.schemeSpecificPart ?: "شماره ناشناس"
        val db = Database(this)
        db.logCall(number, if (call.details.callDirection == Call.Details.DIRECTION_INCOMING) "ورودی" else "خروجی")
        val i = Intent(this, CallScreenActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("number", number)
            putExtra("profile", db.contactFor(number))
        }
        startActivity(i)
        call.registerCallback(object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                if (state == Call.STATE_DISCONNECTED) ActiveCall.call = null
            }
        })
    }
    override fun onCallRemoved(call: Call) { if (ActiveCall.call == call) ActiveCall.call = null; super.onCallRemoved(call) }
}

object ActiveCall { var call: Call? = null }

class CallScreenActivity : android.app.Activity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val number = intent.getStringExtra("number") ?: "شماره ناشناس"
        val profile = intent.getStringExtra("profile") ?: "پرونده‌ای یافت نشد"
        val root = android.widget.LinearLayout(this).apply { orientation = android.widget.LinearLayout.VERTICAL; gravity = android.view.Gravity.CENTER; setPadding(24,24,24,24) }
        root.addView(android.widget.TextView(this).apply { text = "تماس: $number\n\nپرونده اختصاصی:\n$profile"; textSize = 20f; gravity = android.view.Gravity.CENTER; setPadding(8,24,8,24) })
        val call = ActiveCall.call
        if (call?.state == Call.STATE_RINGING) {
            root.addView(android.widget.Button(this).apply { text = "پاسخ"; setOnClickListener { call.answer(android.telecom.VideoProfile.STATE_AUDIO_ONLY); finish() } })
            root.addView(android.widget.Button(this).apply { text = "رد تماس"; setOnClickListener { call.reject(false, null); finish() } })
        } else {
            root.addView(android.widget.Button(this).apply { text = "پایان تماس"; setOnClickListener { call?.disconnect(); finish() } })
        }
        root.addView(android.widget.Button(this).apply { text = "باز کردن پرونده کامل"; setOnClickListener { startActivity(Intent(this@CallScreenActivity, MainActivity::class.java).putExtra("phone",number)) } })
        setContentView(root)
    }
}

class RespondViaMessageService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val number = intent?.data?.schemeSpecificPart
        if (!number.isNullOrBlank()) {
            val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: ""
            if (text.isNotBlank()) {
                try { android.telephony.SmsManager.getDefault().sendTextMessage(number, null, text, null, null); Database(this).logMessage(number, text, "خروجی") } catch (_: Exception) {}
            }
        }
        stopSelf(startId); return START_NOT_STICKY
    }
}

// دریافت اعلان MMS برای احراز نقش SMS؛ پردازش و نمایش محتوای MMS هنوز در این نسخه پیاده‌سازی نشده است.
class MmsReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { /* MMS support is planned for a later version. */ }
}
