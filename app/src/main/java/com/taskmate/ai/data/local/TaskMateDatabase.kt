package com.taskmate.ai.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.sqlite.db.SupportSQLiteDatabase
import com.taskmate.ai.data.local.converter.TaskMateTypeConverters
import com.taskmate.ai.data.local.dao.MetadataDao
import com.taskmate.ai.data.local.dao.ReminderDao
import com.taskmate.ai.data.local.dao.TaskDao
import com.taskmate.ai.data.local.entity.CategoryEntity
import com.taskmate.ai.data.local.entity.ChatMessageEntity
import com.taskmate.ai.data.local.entity.ProjectEntity
import com.taskmate.ai.data.local.entity.ReminderEntity
import com.taskmate.ai.data.local.entity.SubtaskEntity
import com.taskmate.ai.data.local.entity.TaskEntity
import com.taskmate.ai.data.local.entity.TaskSessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        TaskEntity::class,
        SubtaskEntity::class,
        ReminderEntity::class,
        CategoryEntity::class,
        ProjectEntity::class,
        TaskSessionEntity::class,
        ChatMessageEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(TaskMateTypeConverters::class)
abstract class TaskMateDatabase : RoomDatabase() {
    abstract fun taskDao(): TaskDao
    abstract fun reminderDao(): ReminderDao
    abstract fun metadataDao(): MetadataDao

    companion object {
        @Volatile
        private var INSTANCE: TaskMateDatabase? = null

        fun getInstance(context: Context): TaskMateDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: buildDatabase(context.applicationContext).also { INSTANCE = it }
            }
        }

        private fun buildDatabase(context: Context): TaskMateDatabase {
            return Room.databaseBuilder(
                context,
                TaskMateDatabase::class.java,
                "taskmate_ai.db"
            )
                .addCallback(object : Callback() {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        super.onCreate(db)
                        CoroutineScope(Dispatchers.IO).launch {
                            seedDefaultCategories(getInstance(context).metadataDao())
                        }
                    }
                })
                .build()
        }

        suspend fun seedDefaultCategories(metadataDao: MetadataDao) {
            val defaults = listOf(
                CategoryEntity("cat_personal", "ব্যক্তিগত", 0xFF2563EB, "person", isDefault = true),
                CategoryEntity("cat_study", "পড়াশোনা", 0xFF16A34A, "school", isDefault = true),
                CategoryEntity("cat_work", "কাজ ও ব্যবসা", 0xFFF59E0B, "work", isDefault = true),
                CategoryEntity("cat_health", "স্বাস্থ্য ও নামাজ", 0xFF0EA5E9, "favorite", isDefault = true),
                CategoryEntity("cat_finance", "হিসাব-নিকাশ", 0xFF8B5CF6, "account_balance_wallet", isDefault = true)
            )
            metadataDao.insertCategoriesIgnore(defaults)
        }
    }
}
