package com.example.ackalmakistemiyorum

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class MealDatabase(context: Context) :
    SQLiteOpenHelper(context, "meals.db", null, 1) {

    private enum class Vocabulary(val table: String, val link: String, val key: String) {
        TAGS("Tags", "MealTags", "tag_id"),
        INGREDIENTS("Ingredients", "MealIngredients", "ingredient_id")
    }

    override fun onConfigure(db: SQLiteDatabase) {
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE Meals (
                id INTEGER PRIMARY KEY, name TEXT NOT NULL,
                difficulty TEXT NOT NULL, recipe TEXT NOT NULL
            )
        """.trimIndent())
        for (kind in Vocabulary.entries) {
            db.execSQL("""
                CREATE TABLE ${kind.table} (
                    id INTEGER PRIMARY KEY, name TEXT NOT NULL, lookup TEXT NOT NULL UNIQUE
                )
            """.trimIndent())
            db.execSQL("""
                CREATE TABLE ${kind.link} (
                    meal_id INTEGER NOT NULL REFERENCES Meals(id) ON DELETE CASCADE,
                    ${kind.key} INTEGER NOT NULL REFERENCES ${kind.table}(id),
                    PRIMARY KEY (meal_id, ${kind.key})
                )
            """.trimIndent())
        }
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        error("Missing meals database migration from $oldVersion to $newVersion")
    }

    fun save(draft: MealDraft, mealId: Long? = null) {
        val name = draft.name.trim()
        require(name.isNotEmpty())
        val db = writableDatabase
        db.beginTransaction()
        try {
            val values = ContentValues().apply {
                put("name", name)
                put("difficulty", draft.difficulty.name)
                put("recipe", draft.recipe.trim())
            }
            val id = if (mealId == null) {
                db.insertOrThrow("Meals", null, values)
            } else {
                val args = arrayOf(mealId.toString())
                if (db.update("Meals", values, "id = ?", args) != 1) {
                    throw android.database.SQLException("Meal no longer exists")
                }
                for (kind in Vocabulary.entries) db.delete(kind.link, "meal_id = ?", args)
                mealId
            }
            linkNames(db, id, Vocabulary.TAGS, draft.tags)
            linkNames(db, id, Vocabulary.INGREDIENTS, draft.ingredients)
            if (mealId != null) removeUnusedNames(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun delete(mealId: Long) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            db.delete("Meals", "id = ?", arrayOf(mealId.toString()))
            removeUnusedNames(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    private fun removeUnusedNames(db: SQLiteDatabase) {
        for (kind in Vocabulary.entries) {
            db.execSQL("""
                DELETE FROM ${kind.table}
                WHERE NOT EXISTS (
                    SELECT 1 FROM ${kind.link} WHERE ${kind.key} = ${kind.table}.id
                )
            """.trimIndent())
        }
    }

    private fun linkNames(
        db: SQLiteDatabase, mealId: Long, kind: Vocabulary, names: List<String>
    ) {
        for (name in names.map(String::trim).filter(String::isNotEmpty).distinctBy(::vocabularyKey)) {
            val key = vocabularyKey(name)
            db.insertWithOnConflict(kind.table, null, ContentValues().apply {
                put("name", name)
                put("lookup", key)
            }, SQLiteDatabase.CONFLICT_IGNORE)
            val termId = db.rawQuery(
                "SELECT id FROM ${kind.table} WHERE lookup = ?", arrayOf(key)
            ).use {
                check(it.moveToFirst())
                it.getLong(0)
            }
            db.insertOrThrow(kind.link, null, ContentValues().apply {
                put("meal_id", mealId)
                put(kind.key, termId)
            })
        }
    }

    fun list(): List<Meal> {
        val db = readableDatabase
        val tags = readNames(db, Vocabulary.TAGS)
        val ingredients = readNames(db, Vocabulary.INGREDIENTS)
        return db.rawQuery(
            "SELECT id, name, difficulty, recipe FROM Meals ORDER BY id DESC", null
        ).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    val id = cursor.getLong(0)
                    add(Meal(id, MealDraft(
                        name = cursor.getString(1),
                        difficulty = Difficulty.valueOf(cursor.getString(2)),
                        recipe = cursor.getString(3),
                        tags = tags[id].orEmpty(),
                        ingredients = ingredients[id].orEmpty()
                    )))
                }
            }
        }
    }

    private fun readNames(db: SQLiteDatabase, kind: Vocabulary): Map<Long, List<String>> {
        return db.rawQuery("""
            SELECT link.meal_id, term.name FROM ${kind.link} link
            JOIN ${kind.table} term ON term.id = link.${kind.key}
            ORDER BY term.lookup
        """.trimIndent(), null).use { cursor ->
            val names = mutableMapOf<Long, MutableList<String>>()
            while (cursor.moveToNext()) {
                names.getOrPut(cursor.getLong(0), ::mutableListOf).add(cursor.getString(1))
            }
            names
        }
    }
}

private fun vocabularyKey(name: String): String =
    name.lowercase(java.util.Locale.forLanguageTag("tr"))
