package com.filipepimentel.sportcast

import android.app.Activity
import android.os.CancellationSignal
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetCredentialResponse
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

/**
 * ID de cliente OAuth ("Aplicação Web") criado na Google Cloud para a SportCast.
 * Enquanto estiver vazio, o botão "Entrar com Google" avisa que ainda não está configurado.
 */
object ConfigGoogle {
    const val ID_CLIENTE = ""
    val configurado get() = ID_CLIENTE.isNotBlank()
}

/** Pede ao sistema a conta Google do utilizador e devolve o e-mail (ou o motivo de não ter funcionado). */
object LoginGoogle {
    fun pedir(atividade: Activity, aoTerminar: (email: String?, erro: String?) -> Unit) {
        if (!ConfigGoogle.configurado) {
            aoTerminar(null, "O login com Google ainda não está configurado nesta versão.")
            return
        }
        val opcao = GetSignInWithGoogleOption.Builder(ConfigGoogle.ID_CLIENTE).build()
        val pedido = GetCredentialRequest.Builder().addCredentialOption(opcao).build()
        CredentialManager.create(atividade).getCredentialAsync(
            atividade, pedido, CancellationSignal(), androidx.core.content.ContextCompat.getMainExecutor(atividade),
            object : androidx.credentials.CredentialManagerCallback<GetCredentialResponse, GetCredentialException> {
                override fun onResult(result: GetCredentialResponse) {
                    val credencial = result.credential
                    if (credencial is CustomCredential &&
                        credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                    ) {
                        val conta = runCatching { GoogleIdTokenCredential.createFrom(credencial.data) }.getOrNull()
                        if (conta != null) aoTerminar(conta.id, null) else aoTerminar(null, "Não foi possível ler a conta Google.")
                    } else {
                        aoTerminar(null, "Não foi possível ler a conta Google.")
                    }
                }

                override fun onError(e: GetCredentialException) {
                    aoTerminar(
                        null,
                        when (e) {
                            is GetCredentialCancellationException -> null
                            is NoCredentialException -> "Não há nenhuma conta Google neste telemóvel."
                            else -> "Não foi possível entrar com a Google. Tente outra vez."
                        },
                    )
                }
            },
        )
    }
}
