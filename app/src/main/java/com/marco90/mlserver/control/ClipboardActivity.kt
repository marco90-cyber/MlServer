package com.marco90.mlserver.control

import android.app.Activity
import android.app.KeyguardManager
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/** Android fa leggere gli appunti solo a chi è in primo piano: questa schermata trasparente appare per un attimo. */
class ClipboardActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTurnScreenOn(true)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (!hasFocus) return
        ClipReader.done(runCatching {
            getSystemService(ClipboardManager::class.java).primaryClip?.takeIf { it.itemCount > 0 }
                ?.getItemAt(0)?.coerceToText(this)?.toString()
        }.getOrNull().orEmpty())
        finish()
    }
}

object ClipReader {
    @Volatile private var latch: CountDownLatch? = null
    @Volatile private var text = ""

    fun done(value: String) {
        text = value.take(100_000)
        latch?.countDown()
    }

    /** Aspetta fino a 5 secondi. Va chiamata fuori dal thread principale. */
    @Synchronized
    fun read(ctx: Context): Response {
        if (!Settings.canDrawOverlays(ctx) && ScreenService.instance == null) {
            return Response.text(409, "Sul telefono serve \"Mostra sopra altre app\" o l'Accessibilità")
        }
        if (ctx.getSystemService(KeyguardManager::class.java).isDeviceLocked) {
            return Response.text(409, "Il telefono è bloccato: sbloccalo e riprova")
        }
        val wait = CountDownLatch(1)
        text = ""
        latch = wait
        wakeScreen(ctx)
        ctx.startActivity(Intent(ctx, ClipboardActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val answered = wait.await(5, TimeUnit.SECONDS)
        latch = null
        val found = text
        text = ""
        return when {
            !answered -> Response.text(409, "Il telefono non ha risposto: sbloccalo e riprova")
            found.isEmpty() -> Response.text(404, "Gli appunti del telefono sono vuoti")
            else -> Response.text(200, found)
        }
    }
}
