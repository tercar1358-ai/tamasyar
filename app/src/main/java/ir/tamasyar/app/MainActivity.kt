package ir.tamasyar.app

import android.app.Activity
import android.app.role.RoleManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.telephony.SmsManager
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.io.File

class MainActivity : Activity() {
    private lateinit var db: Database
    private lateinit var phone: EditText
    private lateinit var name: EditText
    private lateinit var notes: EditText
    private lateinit var status: TextView
    private val BACKUP = 41
    private val RESTORE = 42
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); db=Database(this); buildUi(); handleSmsIntent(intent); intent.getStringExtra("phone")?.let { phone.setText(it) } }
    private fun buildUi() {
        val root=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; setPadding(24,20,24,24); layoutDirection=View.LAYOUT_DIRECTION_RTL }
        val scroll=ScrollView(this); val body=LinearLayout(this).apply { orientation=LinearLayout.VERTICAL; layoutDirection=View.LAYOUT_DIRECTION_RTL }
        fun text(s:String, size:Float=16f)=TextView(this).apply { text=s; textSize=size; setPadding(4,12,4,8); gravity=Gravity.RIGHT }
        fun field(hint:String, multi:Boolean=false)=EditText(this).apply { this.hint=hint; textSize=16f; gravity=Gravity.RIGHT; if(multi) minLines=2 }
        fun button(s:String, action:()->Unit)=Button(this).apply { text=s; textSize=15f; setOnClickListener { action() } }
        body.addView(text("تماس‌یار | مدیریت تماس، نوبت و فاکتور",22f))
        status=text(db.summary()); body.addView(status)
        body.addView(text("پرونده و مخاطب اختصاصی",19f)); phone=field("شماره تلفن"); name=field("نام و نام خانوادگی"); notes=field("یادداشت و سوابق بیمار",true)
        body.addView(phone); body.addView(name); body.addView(notes)
        body.addView(button("ذخیره مخاطب در دفتر اختصاصی") { if(name.text.isNotBlank() && phone.text.isNotBlank()) { db.addContact(name.text.toString(),phone.text.toString(),notes.text.toString()); refresh("مخاطب ذخیره شد") } else toast("نام و شماره را وارد کنید") })
        body.addView(button("نمایش پرونده این شماره") { showAlert("پرونده تماس",db.contactFor(phone.text.toString())) })
        body.addView(text("نوبت و ویزیت",19f)); val visitDate=field("تاریخ و ساعت نوبت (مثلاً ۱۴۰۵/۰۱/۲۰ - ۱۰:۳۰)"); val visitDetails=field("شرح ویزیت",true); val visitAmount=field("مبلغ ویزیت (تومان)")
        body.addView(visitDate); body.addView(visitDetails); body.addView(visitAmount)
        body.addView(button("ثبت نوبت / ویزیت") { db.addVisit(phone.text.toString(),visitDate.text.toString(),visitDetails.text.toString(),visitAmount.text.toString().toLongOrNull()?:0); refresh("نوبت یا ویزیت ثبت شد") })
        body.addView(text("تعریف تعرفه و طرح درمان",19f)); val priceName=field("عنوان خدمت / طرح درمان"); val priceValue=field("قیمت (تومان)")
        body.addView(priceName); body.addView(priceValue); body.addView(button("ذخیره تعرفه") { db.addPrice(priceName.text.toString(),priceValue.text.toString().toLongOrNull()?:0); refresh("تعرفه ذخیره شد") })
        body.addView(text("صدور فاکتور",19f)); val invoiceTitle=field("شرح خدمات / طرح درمان"); val teeth=field("تعداد دندان‌ها (خودکار از انتخاب دندان‌ها)"); val toothType=field("نوع دندان (دائمی / شیری / ...)"); val materials=field("هزینه مواد اضافه بر سازمان (تومان)"); val distance=field("هزینه مسافت (تومان)"); val condition=field("بیماری خاص / توضیحات"); val total=field("مبلغ کل فاکتور (تومان)"); val paid=field("مبلغ پرداخت‌شده (تومان)")
        listOf(invoiceTitle,toothType,materials,distance,condition,total,paid).forEach { body.addView(it) }
        body.addView(text("تصویر راهنمای شکل و ریشه دندان‌ها",16f))
        body.addView(text("بیمار می‌تواند شکل و تعداد ریشه‌های دندان را با این تصویر مقایسه کند. این تصویر صرفاً راهنمای آموزشی است و به‌تنهایی تأییدکننده کشیده‌شدن دندان نیست.",13f))
        val toothGuide = ImageView(this).apply {
            setImageResource(R.drawable.tooth_root_guide)
            adjustViewBounds = true
            scaleType = android.widget.ImageView.ScaleType.FIT_CENTER
            contentDescription = "تصویر راهنمای دندان‌ها و ریشه‌ها"
        }
        body.addView(toothGuide, LinearLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            topMargin = (8 * resources.displayMetrics.density).toInt()
            bottomMargin = (12 * resources.displayMetrics.density).toInt()
        })
        body.addView(text("انتخاب شماره دندان‌های کشیده‌شده در فاکتور",16f))
        val selectedTeeth = linkedSetOf<Int>()
        val toothButtons = linkedMapOf<Int, Button>()
         val upper = listOf(16,15,14,13,12,11,10,9,8,7,6,5,4,3,2,1)
        val lower = listOf(17,18,19,20,21,22,23,24,25,26,27,28,29,30,31,32)
        val toothInfo=text("دندان‌های کشیده‌شده: هیچ‌کدام",13f)
        fun updateToothCount() { teeth.setText(selectedTeeth.size.toString()); val names=selectedTeeth.sorted().joinToString(", ").ifEmpty { "هیچ‌کدام" }; toothInfo.text="دندان‌های کشیده‌شده: $names"; status.text = db.summary()+"\nدندان‌های کشیده‌شده: $names" }
        fun addJaw(label: String, numbers: List<Int>) {
            body.addView(text(label,14f))
            val horizontal = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled=true; layoutDirection=View.LAYOUT_DIRECTION.LTR }
            val row = LinearLayout(this).apply { orientation=LinearLayout.HORIZONTAL; layoutDirection=View.LAYOUT_DIRECTION.LTR }
            numbers.forEach { number ->
                val b = Button(this).apply { text=number.toString(); textSize=12f; isAllCaps=false; minWidth=0; minimumWidth=0; setPadding(2,8,2,8) }
                b.layoutParams=LinearLayout.LayoutParams((54*resources.displayMetrics.density).toInt(),(72*resources.displayMetrics.density).toInt()).apply { setMargins(2,2,2,2) }
                b.setOnClickListener {
                    if (!selectedTeeth.add(number)) selectedTeeth.remove(number)
                    b.text = if (number in selectedTeeth) "❌\n$number" else number.toString()
                    b.setTextColor(if(number in selectedTeeth) android.graphics.Color.rgb(190,35,35) else android.graphics.Color.BLACK)
                    updateToothCount()
                }
                toothButtons[number]=b; row.addView(b)
            }
            horizontal.addView(row); body.addView(horizontal)
        }
        addJaw("فک بالا", upper); addJaw("فک پایین", lower)
        body.addView(toothInfo)
        body.addView(button("پاک کردن انتخاب دندان‌ها") { selectedTeeth.clear(); toothButtons.forEach { (n,b) -> b.text=n.toString(); b.setTextColor(android.graphics.Color.BLACK) }; updateToothCount(); toothInfo.text="دندان‌های کشیده‌شده: هیچ‌کدام" })
        body.addView(button("ثبت فاکتور") { val selected=selectedTeeth.sorted().joinToString(","); db.addInvoice(phone.text.toString(),invoiceTitle.text.toString(),selectedTeeth.size,toothType.text.toString(),materials.text.toString().toLongOrNull()?:0,distance.text.toString().toLongOrNull()?:0,condition.text.toString(),total.text.toString().toLongOrNull()?:0,paid.text.toString().toLongOrNull()?:0,selected); val balance=(total.text.toString().toLongOrNull()?:0)-(paid.text.toString().toLongOrNull()?:0); showAlert("فاکتور ثبت شد","تعداد دندان‌های علامت‌خورده: ${selectedTeeth.size}\nشماره دندان‌ها: ${selected.ifEmpty { "ندارد" }}\nمانده حساب: $balance تومان"); refresh("فاکتور ذخیره شد") })
        body.addView(text("پیامک",19f)); val smsBody=field("متن پیامک",true)
        body.addView(smsBody); body.addView(button("ارسال پیامک و ثبت در برنامه") { try { val p=phone.text.toString(); SmsManager.getDefault().sendTextMessage(p,null,smsBody.text.toString(),null,null); db.logMessage(p,smsBody.text.toString(),"خروجی"); refresh("درخواست ارسال پیامک انجام شد") } catch(e:Exception) { toast("ارسال ناموفق: ${e.message}") } })
        body.addView(text("تماس",19f)); body.addView(button("تماس با این شماره") { startActivity(Intent(Intent.ACTION_DIAL,Uri.parse("tel:${phone.text}"))) })
        body.addView(text("پشتیبان‌گیری و بازیابی",19f)); body.addView(button("ساخت فایل پشتیبان") { val i=Intent(Intent.ACTION_CREATE_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="application/octet-stream"; putExtra(Intent.EXTRA_TITLE,"tamas-yar-backup.db") }; startActivityForResult(i,BACKUP) }); body.addView(button("بازیابی از فایل پشتیبان") { val i=Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type="*/*" }; startActivityForResult(i,RESTORE) })
        body.addView(button("فعال‌سازی شماره‌گیر و پیامک پیش‌فرض") { requestRoles() })
        body.addView(text("اطلاعات این برنامه در پایگاه داده داخلی و جدا از مخاطبین گوشی نگهداری می‌شود. برای نمایش پرونده روی تماس، برنامه باید شماره‌گیر پیش‌فرض باشد.",13f))
        scroll.addView(body); root.addView(scroll,ViewGroup.LayoutParams(-1,-1)); setContentView(root)
    }
    private fun requestRoles() { val rm=getSystemService(RoleManager::class.java); try { if(rm.isRoleAvailable(RoleManager.ROLE_DIALER) && !rm.isRoleHeld(RoleManager.ROLE_DIALER)) startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_DIALER),10); if(rm.isRoleAvailable(RoleManager.ROLE_SMS) && !rm.isRoleHeld(RoleManager.ROLE_SMS)) startActivityForResult(rm.createRequestRoleIntent(RoleManager.ROLE_SMS),11) } catch(e:Exception) { toast("این نسخه اندروید درخواست نقش را پشتیبانی نمی‌کند") } }
    private fun handleSmsIntent(i:Intent?) { if(i?.action==Intent.ACTION_SENDTO) { val to=i.data?.schemeSpecificPart; if(to!=null && ::phone.isInitialized) phone.setText(to) } }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); handleSmsIntent(intent) }
    override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?) { super.onActivityResult(requestCode,resultCode,data); if(resultCode!=RESULT_OK || data?.data==null) return; try { val uri=data.data!!; if(requestCode==BACKUP) { db.close(); contentResolver.openOutputStream(uri)?.use { out -> File(databasePath()).inputStream().use { it.copyTo(out) } }; db=Database(this); toast("پشتیبان ساخته شد") } else if(requestCode==RESTORE) { db.close(); contentResolver.openInputStream(uri)?.use { input -> File(databasePath()).outputStream().use { input.copyTo(it) } }; db=Database(this); toast("بازیابی انجام شد؛ برنامه را دوباره باز کنید") } } catch(e:Exception) { toast("خطا در فایل پشتیبان: ${e.message}") } }
    private fun databasePath()=getDatabasePath("tamas_yar.db").absolutePath
    private fun refresh(message:String) { status.text=db.summary()+"\n$message" }
    private fun toast(s:String)=Toast.makeText(this,s,Toast.LENGTH_LONG).show()
    private fun showAlert(title:String,msg:String)=android.app.AlertDialog.Builder(this).setTitle(title).setMessage(msg).setPositiveButton("باشه",null).show()
}
