package org.suppressingfire.wemi

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import org.junit.rules.ExternalResource
import org.suppressingfire.wemi.data.SwitchDao
import org.suppressingfire.wemi.data.SwitchDatabase

/**
 * Reusable JUnit 4 rule provisioning an isolated in-memory Room [SwitchDatabase] per test method
 * and closing it reliably in [after].
 */
class InMemorySwitchDbRule : ExternalResource() {
    lateinit var context: Context
        private set
    lateinit var db: SwitchDatabase
        private set
    val dao: SwitchDao
        get() = db.switchDao()

    override fun before() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SwitchDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    override fun after() {
        if (::db.isInitialized) {
            runCatching { db.close() }
        }
    }
}
