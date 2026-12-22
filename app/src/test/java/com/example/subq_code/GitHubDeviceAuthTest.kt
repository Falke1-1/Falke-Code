package com.example.subq_code

import com.example.subq_code.data.GitHubDeviceAuthManager
import com.example.subq_code.data.GitHubPollResult
import com.example.subq_code.data.ModelCatalog
import com.example.subq_code.data.ModelPricing
import com.example.subq_code.data.ProviderProfile
import com.example.subq_code.data.isChatCapableModel
import com.example.subq_code.data.isFreeModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubDeviceAuthTest {

    private val deviceJson = """
        {"device_code":"dc-123","user_code":"ABCD1234",
         "verification_uri":"https://github.com/login/device",
         "expires_in":900,"interval":5}
    """.trimIndent()

    @Test
    fun parsesDeviceCodeResponse() {
        val code = GitHubDeviceAuthManager.parseDeviceCode(deviceJson)
        assertEquals("dc-123", code?.deviceCode)
        assertEquals("ABCD1234", code?.userCode)
        assertEquals("https://github.com/login/device", code?.verificationUri)
        assertEquals(900, code?.expiresIn)
        assertEquals(5, code?.interval)
        assertNull(GitHubDeviceAuthManager.parseDeviceCode("""{"error":"bad"}"""))
    }

    @Test
    fun pollStatesFollowRfc8628() {
        assertEquals(
            GitHubPollResult.Pending,
            GitHubDeviceAuthManager.parsePollResult("""{"error":"authorization_pending"}""")
        )
        assertEquals(
            GitHubPollResult.SlowDown,
            GitHubDeviceAuthManager.parsePollResult("""{"error":"slow_down","interval":10}""")
        )
        assertEquals(
            GitHubPollResult.Expired,
            GitHubDeviceAuthManager.parsePollResult("""{"error":"expired_token"}""")
        )
        assertEquals(
            GitHubPollResult.Denied,
            GitHubDeviceAuthManager.parsePollResult("""{"error":"access_denied"}""")
        )
        assertEquals(
            GitHubPollResult.Success("gho_token"),
            GitHubDeviceAuthManager.parsePollResult(
                """{"access_token":"gho_token","token_type":"bearer","scope":"repo"}"""
            )
        )
    }

    @Test
    fun pollErrorKeepsDescription() {
        val result = GitHubDeviceAuthManager.parsePollResult(
            """{"error":"incorrect_client_credentials","error_description":"The client_id is invalid"}"""
        )
        assertTrue(result is GitHubPollResult.Error)
        assertTrue((result as GitHubPollResult.Error).message.contains("client_id"))
    }

    @Test
    fun parsesUserProfile() {
        val user = GitHubDeviceAuthManager.parseUser(
            """{"login":"Falke1-1","name":"Arseniy","avatar_url":"https://avatars.githubusercontent.com/u/1"}"""
        )
        assertEquals("Falke1-1", user?.login)
        assertEquals("Arseniy", user?.name)
        assertTrue(user?.avatarUrl.orEmpty().startsWith("https://"))
    }

    @Test
    fun parsesReposWithCloneUrlAndVisibility() {
        val repos = GitHubDeviceAuthManager.parseRepos(
            """
            [
              {"full_name":"Falke1-1/Falke-Code","name":"Falke-Code",
               "owner":{"login":"Falke1-1"},"private":true,
               "clone_url":"https://github.com/Falke1-1/Falke-Code.git",
               "html_url":"https://github.com/Falke1-1/Falke-Code",
               "language":"Kotlin","description":"agent"},
              {"full_name":"broken","clone_url":""}
            ]
            """.trimIndent()
        )
        assertEquals(1, repos.size)
        assertEquals("Falke-Code", repos.first().name)
        assertEquals("Falke1-1", repos.first().owner)
        assertTrue(repos.first().private)
        assertTrue(repos.first().cloneUrl.endsWith(".git"))
    }

    @Test
    fun formatsUserCodeAndCountdown() {
        assertEquals("ABCD-1234", GitHubDeviceAuthManager.formatUserCode("abcd1234"))
        assertEquals("ABCD-1234", GitHubDeviceAuthManager.formatUserCode("ABCD-1234"))
        assertEquals("14:59", GitHubDeviceAuthManager.formatCountdown(899))
        assertEquals("0:05", GitHubDeviceAuthManager.formatCountdown(5))
    }

    @Test
    fun openRouterDefaultsToFreeRouterWithoutStalePresets() {
        val presets = ModelCatalog.forProvider(ProviderProfile.OPENROUTER).map { it.id }
        assertEquals("openrouter/free", ProviderProfile.OPENROUTER.defaultModel)
        assertEquals("openrouter/free", presets.first())
        assertTrue(presets.contains("anthropic/claude-sonnet-4"))
        // Мёртвые :free слоты больше не зашиты в код.
        assertFalse(presets.any { it.endsWith(":free") })
        assertEquals("https://openrouter.ai/api/v1", ProviderProfile.OPENROUTER.defaultBaseUrl)
        // GitHub Models закрыт: его провайдера больше нет, Device Flow остался.
        assertFalse(ProviderProfile.entries.any { it.id == "github_models" })
    }

    @Test
    fun freeModelDetectionUsesZeroPricingOrFreeSuffix() {
        assertTrue(isFreeModel("openrouter/free", null))
        assertTrue(isFreeModel("vendor/model:free", null))
        assertTrue(
            isFreeModel("vendor/zero-priced", ModelPricing(inputPerMillion = 0.0, outputPerMillion = 0.0))
        )
        assertFalse(
            isFreeModel("vendor/paid", ModelPricing(inputPerMillion = 0.5, outputPerMillion = 1.5))
        )
        assertFalse(isFreeModel("vendor/unknown", null))
        // Бесплатные аудио/image-модели не должны попадать в чат.
        assertTrue(isChatCapableModel("deepseek/deepseek-r1:free"))
        assertFalse(isChatCapableModel("google/lyria-4"))
        assertFalse(isChatCapableModel("openai/whisper-large-v3"))
        assertFalse(isChatCapableModel("vendor/embedding-model"))
    }

    @Test
    fun clipboardCodeHasNoDashAndVerificationUrlCarriesIt() {
        val json = """
            {"device_code":"dc","user_code":"6eb9-26ed","verification_uri":"https://github.com/login/device",
             "verification_uri_complete":"https://github.com/login/device?user_code=6EB9-26ED",
             "expires_in":900,"interval":5}
        """.trimIndent()
        val code = GitHubDeviceAuthManager.parseDeviceCode(json)!!
        assertEquals("6EB926ED", GitHubDeviceAuthManager.clipboardUserCode(code.userCode))
        assertEquals("6EB9-26ED", GitHubDeviceAuthManager.formatUserCode(code.userCode))
        assertEquals(
            "https://github.com/login/device?user_code=6EB9-26ED",
            GitHubDeviceAuthManager.verificationUrl(code)
        )
        // Если GitHub не прислал complete-ссылку, собираем её сами из 8 символов.
        val withoutComplete = code.copy(verificationUriComplete = "")
        assertEquals(
            "https://github.com/login/device?user_code=6EB926ED",
            GitHubDeviceAuthManager.verificationUrl(withoutComplete)
        )
    }
}
