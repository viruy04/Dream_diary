package com.example.dreamdiary.db

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

// Таблицы
class DBHelper(context: Context?) :
    android.database.sqlite.SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        private const val DATABASE_VERSION = 2
        private const val DATABASE_NAME = "dreamDiary.db"

        const val COLUMN_ID = "id"

        const val TABLE_PROFILE = "profile"
        const val COLUMN_PROFILE_NAME = "name"
        const val COLUMN_BIRTH_DATE = "birth_date"

        const val TABLE_DREAMS = "dreams"
        const val COLUMN_TITLE = "title"
        const val COLUMN_DESCRIPTION = "description"
        const val COLUMN_DREAM_DATE = "dream_date"
        const val COLUMN_CREATED_AT = "created_at"
        const val COLUMN_MOOD = "mood"
        const val COLUMN_TAGS = "tags"

        const val TABLE_ACHIEVEMENTS = "achievements"
        const val COLUMN_CODE = "code"
        const val COLUMN_UNLOCKED_AT = "unlocked_at"
    }

    override fun onCreate(db: SQLiteDatabase?) {
        db?.execSQL(
            "create table $TABLE_PROFILE ($COLUMN_ID integer primary key autoincrement, " +
                    "$COLUMN_PROFILE_NAME text, $COLUMN_BIRTH_DATE text);"
        )
        db?.execSQL(
            "create table $TABLE_DREAMS ($COLUMN_ID integer primary key autoincrement, " +
                    "$COLUMN_TITLE text, $COLUMN_DESCRIPTION text, $COLUMN_DREAM_DATE text, " +
                    "$COLUMN_CREATED_AT integer, $COLUMN_MOOD text, $COLUMN_TAGS text);"
        )
        db?.execSQL(
            "create table $TABLE_ACHIEVEMENTS ($COLUMN_CODE text primary key, " +
                    "$COLUMN_UNLOCKED_AT text);"
        )
    }

    override fun onUpgrade(db: SQLiteDatabase?, p1: Int, p2: Int) {
        db?.execSQL("drop table if exists $TABLE_PROFILE")
        db?.execSQL("drop table if exists $TABLE_DREAMS")
        db?.execSQL("drop table if exists $TABLE_ACHIEVEMENTS")
        onCreate(db)
    }
}