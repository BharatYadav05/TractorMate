package com.example

import com.example.utils.AppLanguage
import com.example.utils.LocalizationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
  @Test
  fun addition_isCorrect() {
    assertEquals(4, 2 + 2)
  }

  @Test
  fun `verify english strings loaded correctly`() {
    val enStrings = LocalizationManager.getStrings(AppLanguage.ENGLISH)
    assertEquals("TractorMate", enStrings.appName)
    assertEquals("Sign In", enStrings.tabSignIn)
    assertEquals("Register", enStrings.tabRegister)
    assertEquals("Welcome Back", enStrings.welcomeBack)
    assertEquals("Password", enStrings.password)
    assertEquals("Forgot Password?", enStrings.forgotPassword)
  }

  @Test
  fun `verify hindi strings loaded correctly`() {
    val hiStrings = LocalizationManager.getStrings(AppLanguage.HINDI)
    assertEquals("TractorMate", hiStrings.appName)
    assertEquals("लॉगिन", hiStrings.tabSignIn)
    assertEquals("रजिस्टर", hiStrings.tabRegister)
    assertEquals("वापसी पर स्वागत है", hiStrings.welcomeBack)
    assertEquals("पासवर्ड", hiStrings.password)
    assertEquals("पासवर्ड भूल गए?", hiStrings.forgotPassword)
  }

  @Test
  fun `verify work types localized accurately in both languages`() {
    val cultEn = LocalizationManager.getWorkTypeDisplay("cultivator", AppLanguage.ENGLISH)
    val cultHi = LocalizationManager.getWorkTypeDisplay("cultivator", AppLanguage.HINDI)
    assertEquals("Cultivator", cultEn)
    assertEquals("कल्टीवेटर", cultHi)

    val rotaEn = LocalizationManager.getWorkTypeDisplay("rotavator", AppLanguage.ENGLISH)
    val rotaHi = LocalizationManager.getWorkTypeDisplay("rotavator", AppLanguage.HINDI)
    assertEquals("Rotavator", rotaEn)
    assertEquals("रोटावेटर", rotaHi)
  }

  @Test
  fun `verify payment mode displays properly in both languages`() {
    val cashEn = LocalizationManager.getPaymentModeDisplay("cash", AppLanguage.ENGLISH)
    val cashHi = LocalizationManager.getPaymentModeDisplay("cash", AppLanguage.HINDI)
    assertEquals("Cash", cashEn)
    assertEquals("नकद (Cash)", cashHi)
  }

  @Test
  fun `verify voice phone cleaning and localized voice strings`() {
    assertEquals("1234567890", com.example.services.ai.VoiceAiParser.cleanPhoneNumber("+91 12345-67890"))
    assertEquals("9876543210", com.example.services.ai.VoiceAiParser.cleanPhoneNumber("09876543210"))
    val en = LocalizationManager.getStrings(AppLanguage.ENGLISH)
    val hi = LocalizationManager.getStrings(AppLanguage.HINDI)
    assertEquals("AI Voice Entry", en.voiceEntryTitle)
    assertEquals("AI आवाज़ एंट्री", hi.voiceEntryTitle)
  }
}

