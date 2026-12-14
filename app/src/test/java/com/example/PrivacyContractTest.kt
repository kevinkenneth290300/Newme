package com.example

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PrivacyContractTest {
    private val context get() = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `default app does not request internet access`() {
        val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_PERMISSIONS)
        assertFalse("The default app must stay offline", info.requestedPermissions.orEmpty().contains("android.permission.INTERNET"))
    }

    @Test
    fun `automatic backup stays disabled`() {
        assertFalse("Backup requires explicit encrypted export", context.applicationInfo.flags and ApplicationInfo.FLAG_ALLOW_BACKUP != 0)
    }
}