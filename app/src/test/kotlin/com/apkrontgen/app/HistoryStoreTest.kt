package com.apkrontgen.app

import android.content.Context
import com.apkrontgen.app.history.HistoryStore
import java.io.File
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class HistoryStoreTest {
    private val ctx: Context = RuntimeEnvironment.getApplication()
    private fun report(p: String) = TestSupport.report(p)

    @Test
    fun recordsInAppFilesOnly() {
        val r = report("olcum-sdk/banka.facts.json")
        HistoryStore.clear(ctx)
        HistoryStore.record(ctx, r); HistoryStore.record(ctx, r)
        assertEquals(1, HistoryStore.scans(ctx, r.facts.manifest.packageName).size)
        assertTrue(File(ctx.filesDir, "gecmis").walk().all { it.canonicalPath.startsWith(ctx.filesDir.canonicalPath) })
    }
}
