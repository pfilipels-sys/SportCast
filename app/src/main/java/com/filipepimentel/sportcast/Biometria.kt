package com.filipepimentel.sportcast

import android.app.Activity
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal

/** Impressão digital (ou outro sensor biométrico forte) do próprio telemóvel, como alternativa à palavra-passe. */
object Biometria {
    /** Só a partir do Android 11, e só se o telemóvel tiver o sensor e pelo menos uma impressão registada. */
    fun disponivel(c: Context): Boolean {
        if (Build.VERSION.SDK_INT < 30) return false
        val gestor = c.getSystemService(BiometricManager::class.java) ?: return false
        return gestor.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG) ==
            BiometricManager.BIOMETRIC_SUCCESS
    }

    /** Mostra a janela do sistema; [aoTerminar] recebe true se a impressão digital foi reconhecida. */
    fun pedir(a: Activity, titulo: String, subtitulo: String, aoTerminar: (Boolean) -> Unit) {
        if (!disponivel(a)) {
            aoTerminar(false)
            return
        }
        var respondido = false
        fun responder(certo: Boolean) {
            if (respondido) return
            respondido = true
            aoTerminar(certo)
        }
        val executor = a.mainExecutor
        runCatching {
            BiometricPrompt.Builder(a)
                .setTitle(titulo)
                .setSubtitle(subtitulo)
                .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG)
                .setNegativeButton("Usar palavra-passe", executor) { _, _ -> responder(false) }
                .build()
                .authenticate(
                    CancellationSignal(), executor,
                    object : BiometricPrompt.AuthenticationCallback() {
                        override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = responder(true)
                        override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) = responder(false)
                    },
                )
        }.onFailure { responder(false) }
    }
}
