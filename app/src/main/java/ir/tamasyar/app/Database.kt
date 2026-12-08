package ir.tamasyar.app

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class Database(context: Context) : SQLiteOpenHelper(context, "tamas_yar.db", null, 2) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE contacts(id INTEGER PRIMARY KEY AUTOINCREMENT, name TEXT NOT NULL, phone TEXT UNIQUE, notes TEXT DEFAULT '')")
        db.execSQL("CREATE TABLE visits(id INTEGER PRIMARY KEY AUTOINCREMENT, contact_id INTEGER, date TEXT, details TEXT, amount INTEGER DEFAULT 0)")
        db.execSQL("CREATE TABLE invoices(id INTEGER PRIMARY KEY AUTOINCREMENT, contact_id INTEGER, title TEXT, teeth_count INTEGER, tooth_type TEXT, materials INTEGER, distance INTEGER, special_condition TEXT, amount INTEGER, paid INTEGER DEFAULT 0, extracted_teeth TEXT DEFAULT '', created_at TEXT)")
        db.execSQL("CREATE TABLE messages(id INTEGER PRIMARY KEY AUTOINCREMENT, phone TEXT, body TEXT, direction TEXT, date TEXT)")
        db.execSQL("CREATE TABLE calls(id INTEGER PRIMARY KEY AUTOINCREMENT, phone TEXT, direction TEXT, date TEXT, duration INTEGER DEFAULT 0)")
        db.execSQL("CREATE TABLE prices(id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT, price INTEGER)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE invoices ADD COLUMN extracted_teeth TEXT DEFAULT ''")
    }
    fun addContact(name: String, phone: String, notes: String): Boolean {
        val v = ContentValues().apply { put("name", name); put("phone", phone); put("notes", notes) }
        return writableDatabase.insertWithOnConflict("contacts", null, v, SQLiteDatabase.CONFLICT_REPLACE) != -1L
    }
    fun contactFor(phone: String): String {
        val c = readableDatabase.rawQuery("SELECT name, notes FROM contacts WHERE phone=? LIMIT 1", arrayOf(phone))
        val result = if (c.moveToFirst()) "${c.getString(0)}\n${c.getString(1) ?: ""}" else "مخاطب در دفتر اختصاصی ثبت نشده است"
        c.close(); return result
    }
    fun addVisit(phone: String, date: String, details: String, amount: Long) {
        val id = contactId(phone); writableDatabase.execSQL("INSERT INTO visits(contact_id,date,details,amount) VALUES(?,?,?,?)", arrayOf(id, date, details, amount))
    }
    fun addInvoice(phone: String, title: String, teeth: Int, toothType: String, materials: Long, distance: Long, condition: String, amount: Long, paid: Long, extractedTeeth: String) {
        val id = contactId(phone)
        writableDatabase.execSQL("INSERT INTO invoices(contact_id,title,teeth_count,tooth_type,materials,distance,special_condition,amount,paid,extracted_teeth,created_at) VALUES(?,?,?,?,?,?,?,?,?,?,datetime('now','localtime'))", arrayOf(id,title,teeth,toothType,materials,distance,condition,amount,paid,extractedTeeth))
    }
    private fun contactId(phone: String): Long {
        val c = readableDatabase.rawQuery("SELECT id FROM contacts WHERE phone=?", arrayOf(phone)); val id = if(c.moveToFirst()) c.getLong(0) else -1L; c.close(); return id
    }
    fun logMessage(phone: String, body: String, direction: String) { writableDatabase.execSQL("INSERT INTO messages(phone,body,direction,date) VALUES(?,?,?,datetime('now','localtime'))", arrayOf(phone,body,direction)) }
    fun logCall(phone: String, direction: String) { writableDatabase.execSQL("INSERT INTO calls(phone,direction,date) VALUES(?,?,datetime('now','localtime'))", arrayOf(phone,direction)) }
    fun addPrice(title: String, price: Long) { writableDatabase.execSQL("INSERT INTO prices(title,price) VALUES(?,?)", arrayOf(title,price)) }
    fun summary(): String {
        fun count(table: String): Int { val c=readableDatabase.rawQuery("SELECT COUNT(*) FROM $table",null); c.moveToFirst(); val n=c.getInt(0); c.close(); return n }
        return "مخاطبین: ${count("contacts")}   |   نوبت/ویزیت: ${count("visits")}   |   فاکتورها: ${count("invoices")}\nتماس‌های ثبت‌شده: ${count("calls")}   |   پیامک‌ها: ${count("messages")}"
    }
}
