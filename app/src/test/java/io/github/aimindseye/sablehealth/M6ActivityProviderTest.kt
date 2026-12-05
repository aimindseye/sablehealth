package io.github.aimindseye.sablehealth

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.content.pm.Signature
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowContentResolver
import java.time.Instant

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class M6ActivityProviderTest {
    private val base = ApplicationProvider.getApplicationContext<Context>()
    private val caller = "fixture.health"
    private val context =
        object : ContextWrapper(base) {
            override fun getPackageName(): String = caller
        }

    @Test
    fun signedProviderReadsOnlyFixedUriAndRejectsMalformedOrMissingRows() =
        runBlocking {
            val fixture = installFixture("0102", "0102")
            check(context.packageManager.checkSignatures(caller, BRIDGE_PACKAGE) == PackageManager.SIGNATURE_MATCH)
            val result = readM6Activity(context)
            check(result.single().value == 1.25)
            check(fixture.reads == 1)
            fixture.response = { MatrixCursor(arrayOf("value")) }
            check(readM6Activity(context).isEmpty())
            fixture.response = { null }
            check(readM6Activity(context).isEmpty())
            fixture.response = { error("fixture unavailable") }
            check(readM6Activity(context).isEmpty())
            check(fixture.reads == 4)
        }

    @Test
    fun differentlySignedProviderIsNeverQueried() =
        runBlocking {
            val fixture = installFixture("0102", "0304")
            check(context.packageManager.checkSignatures(caller, BRIDGE_PACKAGE) == PackageManager.SIGNATURE_NO_MATCH)
            check(readM6Activity(context).isEmpty())
            check(fixture.reads == 0)
        }

    @Test
    fun recoveryRouteHasSameSignatureAndFixedQueryBoundary() =
        runBlocking {
            val fixture = installFixture("0102", "0102")
            fixture.expectedPath = "v3/recovery"
            fixture.response = {
                MatrixCursor(summaryColumns.toTypedArray()).apply {
                    val now = Instant.parse("2026-01-02T12:00:00Z")
                    addRow(
                        arrayOf<Any?>(
                            3,
                            "daily-heart-rate-variability",
                            "2026-01-02",
                            "UTC",
                            "GOOGLE_DEFAULT_RECONCILED",
                            "ms",
                            now.toString(),
                            42.5,
                            "FRESH",
                            "COMPLETE",
                            now.toEpochMilli(),
                        ),
                    )
                }
            }
            check(readM7Recovery(context).single().value == 42.5)
            check(fixture.reads == 1)
            fixture.response = { error("fixture unavailable") }
            check(readM7Recovery(context).isEmpty())
        }

    private fun installFixture(
        callerSignature: String,
        bridgeSignature: String,
    ): M6FixtureProvider {
        val packages = shadowOf(base.packageManager)
        packages.installPackage(signedPackage(caller, callerSignature))
        val bridge = signedPackage(BRIDGE_PACKAGE, bridgeSignature)
        val info =
            ProviderInfo().apply {
                name = M6FixtureProvider::class.java.name
                authority = SUMMARY_AUTHORITY
                packageName = BRIDGE_PACKAGE
                applicationInfo = bridge.applicationInfo
                exported = true
                enabled = true
            }
        bridge.providers = arrayOf(info)
        packages.installPackage(bridge)
        val fixture = M6FixtureProvider(::validCursor)
        fixture.attachInfo(base, info)
        ShadowContentResolver.registerProviderInternal(SUMMARY_AUTHORITY, fixture)
        check(context.packageManager.resolveContentProvider(SUMMARY_AUTHORITY, 0)?.packageName == BRIDGE_PACKAGE)
        return fixture
    }

    private fun signedPackage(
        name: String,
        certificate: String,
    ): PackageInfo =
        PackageInfo().apply {
            packageName = name
            signatures = arrayOf(Signature(certificate))
            applicationInfo =
                ApplicationInfo().apply {
                    packageName = name
                    flags = ApplicationInfo.FLAG_INSTALLED
                    enabled = true
                }
        }

    private fun validCursor(): Cursor {
        val now = Instant.parse("2026-12-04T12:00:00Z")
        return MatrixCursor(summaryColumns.toTypedArray()).apply {
            addRow(
                arrayOf<Any?>(
                    2,
                    "distance",
                    "2026-12-04",
                    "UTC",
                    "GOOGLE_DEFAULT_RECONCILED",
                    "km",
                    now.toString(),
                    1.25,
                    "FRESH",
                    "COMPLETE",
                    now.toEpochMilli(),
                ),
            )
        }
    }
}

private class M6FixtureProvider(
    var response: () -> Cursor?,
) : ContentProvider() {
    var expectedPath = "v2/activity"
    var reads = 0
        private set

    override fun onCreate() = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? {
        check(uri.toString() == "content://$SUMMARY_AUTHORITY/$expectedPath")
        check(projection == null && selection == null && selectionArgs == null)
        check(sortOrder == null)
        reads++
        return response()
    }

    override fun getType(uri: Uri): String? = null

    override fun insert(
        uri: Uri,
        values: ContentValues?,
    ): Uri? = error("Read only fixture")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = error("Read only fixture")

    override fun delete(
        uri: Uri,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = error("Read only fixture")
}
