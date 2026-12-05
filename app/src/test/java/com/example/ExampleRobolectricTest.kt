package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app_name and firestore_database_id from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Akbar Driver Pro", appName)
        val dbId = context.getString(R.string.firestore_database_id)
        assertEquals("ai-studio-android-akbardri-ef4d8fa5-efc3-4980-9ec0-d5f5d182a036", dbId)
    }
}
