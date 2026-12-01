package io.github.aimindseye.sablehealth

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupSessionFailureTest {
    private val category = BackupCategory("ui", "Appearance", "Fixture")
    private val data = mapOf("ui/" to "1")

    @Test
    fun transferCancellationClearsSecretAndBusyState() =
        runBlocking {
            val session = BackupSession(store())
            val phrase = UUID.randomUUID().toString()
            session.password = phrase
            session.confirmation = phrase
            var captured: CharArray? = null
            val failure =
                runCatching {
                    session.transfer(false) { secret ->
                        captured = secret
                        check(session.busy && !session.canOpen && !session.canSave)
                        throw CancellationException("fixture cancellation")
                    }
                }.exceptionOrNull()
            check(failure is CancellationException)
            check(!session.busy && session.preview == null)
            check(session.password.isEmpty() && session.confirmation.isEmpty())
            check(requireNotNull(captured).all { it == '\u0000' })
        }

    @Test
    fun refusedRestoreDoesNotReportSuccessAndCanBeRetried() =
        runBlocking {
            var refuse = true
            val session = BackupSession(store { if (refuse) error("fixture refusal") })
            session.password = UUID.randomUUID().toString()
            session.transfer(false) { data }
            session.pending = category
            session.restore(category) { error("unexpected success") }
            check(session.message.contains("refused") && !session.busy)
            check(session.pending == null && session.preview == data)
            refuse = false
            var changed = false
            session.restore(category) { changed = true }
            check(changed && session.message.startsWith("Restored:"))
        }

    @Test
    fun restoreCancellationDoesNotInvokeCompletion() =
        runBlocking {
            val session = BackupSession(store { throw CancellationException("fixture cancellation") })
            session.password = UUID.randomUUID().toString()
            session.transfer(false) { data }
            session.pending = category
            val failure = runCatching { session.restore(category) { error("unexpected success") } }.exceptionOrNull()
            check(failure is CancellationException)
            check(!session.busy && session.pending == null && session.preview == data)
        }

    @Test
    fun passphraseLengthBoundariesAndMismatch() {
        val session = BackupSession(store())
        val filler = UUID.randomUUID().toString().take(1)
        session.password = filler.repeat(11)
        check(!session.canOpen && !session.canSave)
        session.password = filler.repeat(12)
        check(session.canOpen && !session.canSave)
        session.confirmation = session.password
        check(session.canSave)
        session.password = filler.repeat(128)
        check(session.canOpen && !session.canSave)
        session.password = filler.repeat(129)
        check(!session.canOpen && !session.canSave)
    }

    private fun store(onRestore: () -> Unit = {}): LocalBackupStore =
        object : LocalBackupStore {
            override val categories = listOf(category)

            override fun snapshot() = data

            override fun validate(values: Map<String, String>) = Unit

            override fun restore(
                category: String,
                values: Map<String, String>,
            ) {
                check(category == this@BackupSessionFailureTest.category.id && values == data)
                onRestore()
            }
        }
}
