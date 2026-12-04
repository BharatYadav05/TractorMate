package com.example

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ui.viewmodel.AppViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("TractorMate", appName)
  }

  @Test
  fun `launch main activity`() {
    androidx.test.core.app.ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      scenario.onActivity { activity ->
        assertNotNull(activity)
      }
    }
  }

  @Test
  fun `voice parser extracts farmer details cleanly`() {
    val json = """
      {
        "intent": "ADD_FARMER",
        "farmerName": "Ram",
        "village": "India",
        "phone": "+91 12345 67890",
        "notes": "Regular customer"
      }
    """.trimIndent()
    val outcome = com.example.services.ai.VoiceAiParser.parseJsonToOutcome(
      jsonString = json,
      existingFarmers = emptyList(),
      userTools = listOf(
        com.example.data.TractorTool(name = "Cultivator", defaultRate = 600.0),
        com.example.data.TractorTool(name = "Rotavator", defaultRate = 800.0)
      ),
      defaultTractorId = 1L,
      appLanguage = com.example.utils.AppLanguage.ENGLISH
    )
    assert(outcome is com.example.services.ai.VoiceParseOutcome.FarmerParsed)
    val draft = (outcome as com.example.services.ai.VoiceParseOutcome.FarmerParsed).draft
    assertEquals("Ram", draft.name)
    assertEquals("India", draft.village)
    assertEquals("1234567890", draft.phone)
  }

  @Test
  fun `voice parser matches existing farmer and fills default rate`() {
    val existing = listOf(
      com.example.data.Farmer(id = 7L, name = "Ram", phone = "1234567890", village = "India")
    )
    val json = """
      {
        "intent": "ADD_WORK",
        "farmerName": "Ram",
        "matchedFarmerId": 7,
        "workType": "Rotavator",
        "area": 3.0
      }
    """.trimIndent()
    val outcome = com.example.services.ai.VoiceAiParser.parseJsonToOutcome(
      jsonString = json,
      existingFarmers = existing,
      userTools = listOf(
        com.example.data.TractorTool(name = "Cultivator", defaultRate = 600.0),
        com.example.data.TractorTool(name = "Rotavator", defaultRate = 850.0)
      ),
      defaultTractorId = 2L,
      appLanguage = com.example.utils.AppLanguage.ENGLISH
    )
    assert(outcome is com.example.services.ai.VoiceParseOutcome.WorkParsed)
    val draft = (outcome as com.example.services.ai.VoiceParseOutcome.WorkParsed).draft
    assertEquals(false, draft.isNewFarmer)
    assertEquals(7L, draft.matchedFarmerId)
    assertEquals("Rotavator", draft.workType)
    assertEquals(3.0, draft.area, 0.001)
    assertEquals(850.0, draft.rate, 0.001)
  }

  @Test
  fun `voice parser flags unknown farmer as new farmer in work preview`() {
    val json = """
      {
        "intent": "ADD_WORK",
        "farmerName": "Shyam",
        "matchedFarmerId": null,
        "village": "Rampur",
        "workType": "Cultivator",
        "area": 2.0,
        "totalAmount": 1200.0
      }
    """.trimIndent()
    val outcome = com.example.services.ai.VoiceAiParser.parseJsonToOutcome(
      jsonString = json,
      existingFarmers = emptyList(),
      userTools = listOf(
        com.example.data.TractorTool(name = "Cultivator", defaultRate = 500.0),
        com.example.data.TractorTool(name = "Rotavator", defaultRate = 800.0)
      ),
      defaultTractorId = 1L,
      appLanguage = com.example.utils.AppLanguage.HINDI
    )
    assert(outcome is com.example.services.ai.VoiceParseOutcome.WorkParsed)
    val draft = (outcome as com.example.services.ai.VoiceParseOutcome.WorkParsed).draft
    assertEquals(true, draft.isNewFarmer)
    assertEquals("Shyam", draft.farmerName)
    assertEquals("Rampur", draft.farmerVillage)
    assertEquals(600.0, draft.rate, 0.001)
  }

  @Test
  fun `validator rejects work record missing date customer and amount`() {
    val invalidDraft = com.example.services.ai.VoiceWorkDraft(
      farmerName = "   ",
      matchedFarmerId = null,
      farmerVillage = "",
      farmerPhone = "",
      isNewFarmer = true,
      workType = "Rotavator",
      area = 0.0,
      rate = 0.0,
      tractorId = 1L,
      date = 0L
    )
    val result = com.example.services.ai.VoiceRecordValidator.validateWorkForSave(
      draft = invalidDraft,
      appLanguage = com.example.utils.AppLanguage.ENGLISH
    )
    assert(result is com.example.services.ai.VoiceValidationResult.Invalid)
    val invalid = result as com.example.services.ai.VoiceValidationResult.Invalid
    assert(com.example.services.ai.MandatoryField.DATE in invalid.missingFields)
    assert(com.example.services.ai.MandatoryField.CUSTOMER in invalid.missingFields)
    assert(com.example.services.ai.MandatoryField.AMOUNT in invalid.missingFields)
  }

  @Test
  fun `validator accepts valid work record and enforces db entity guard`() {
    val now = System.currentTimeMillis()
    val validDraft = com.example.services.ai.VoiceWorkDraft(
      farmerName = "Ram",
      matchedFarmerId = 7L,
      farmerVillage = "India",
      farmerPhone = "1234567890",
      isNewFarmer = false,
      workType = "Rotavator",
      area = 3.0,
      rate = 800.0,
      tractorId = 1L,
      date = now
    )
    val draftResult = com.example.services.ai.VoiceRecordValidator.validateWorkForSave(
      draft = validDraft,
      appLanguage = com.example.utils.AppLanguage.ENGLISH,
      nowMillis = now
    )
    assert(draftResult is com.example.services.ai.VoiceValidationResult.Valid)

    val badEntity = com.example.data.WorkEntry(
      date = 0L,
      farmerId = 0L,
      workType = "Rotavator",
      area = 2.0,
      rate = 0.0,
      amount = 0.0,
      tractorId = 1L
    )
    val entityResult = com.example.services.ai.VoiceRecordValidator.validateWorkEntryBeforeDbInsert(
      entry = badEntity,
      customerName = "",
      appLanguage = com.example.utils.AppLanguage.HINDI,
      nowMillis = now
    )
    assert(entityResult is com.example.services.ai.VoiceValidationResult.Invalid)
    val invalidEntity = entityResult as com.example.services.ai.VoiceValidationResult.Invalid
    assertEquals(3, invalidEntity.missingFields.size)
  }

  @Test
  fun `voice parser handles general query summaries and iso dates`() {
    val queryJson = """
      {
        "intent": "ANSWER_QUERY",
        "farmerName": "",
        "replyTitle": "This Month Earning Summary",
        "assistantReply": "• This Month Work Earning: ₹5,000\n• Expenses: ₹1,200\n• Net Profit: ₹3,800",
        "suggestedFollowUps": ["Who has pending payments?", "How much did I spend on diesel?"]
      }
    """.trimIndent()

    val outcome = com.example.services.ai.VoiceAiParser.parseJsonToOutcome(
      jsonString = queryJson,
      existingFarmers = emptyList(),
      userTools = listOf(
        com.example.data.TractorTool(name = "Cultivator", defaultRate = 600.0),
        com.example.data.TractorTool(name = "Rotavator", defaultRate = 800.0)
      ),
      defaultTractorId = 1L,
      appLanguage = com.example.utils.AppLanguage.ENGLISH
    )
    assert(outcome is com.example.services.ai.VoiceParseOutcome.QueryAnswered)
    val answered = outcome as com.example.services.ai.VoiceParseOutcome.QueryAnswered
    assertEquals("This Month Earning Summary", answered.title)
    assert(answered.answer.contains("₹5,000"))
    assertEquals(2, answered.suggestedFollowUps.size)

    val workWithDateJson = """
      {
        "intent": "ADD_WORK",
        "farmerName": "Mohan",
        "workType": "Cultivator",
        "area": 2.0,
        "rate": 500.0,
        "dateIso": "2026-12-01"
      }
    """.trimIndent()
    val workOutcome = com.example.services.ai.VoiceAiParser.parseJsonToOutcome(
      jsonString = workWithDateJson,
      existingFarmers = emptyList(),
      userTools = listOf(
        com.example.data.TractorTool(name = "Cultivator", defaultRate = 500.0),
        com.example.data.TractorTool(name = "Rotavator", defaultRate = 800.0)
      ),
      defaultTractorId = 1L,
      appLanguage = com.example.utils.AppLanguage.ENGLISH
    )
    assert(workOutcome is com.example.services.ai.VoiceParseOutcome.WorkParsed)
    val workDraft = (workOutcome as com.example.services.ai.VoiceParseOutcome.WorkParsed).draft
    assert(com.example.services.ai.VoiceRecordValidator.isValidDate(workDraft.date))
    assertEquals(1000.0, workDraft.computedAmount, 0.001)
  }

  @Test
  fun `voice parser handles update farmer payment expense and hinglish replies`() {
    val farmers = listOf(
      com.example.data.Farmer(id = 10L, name = "Adarsh Yadav", phone = "9999999999", village = "Chaurahapur")
    )

    // 1. UPDATE_FARMER
    val updateJson = """
      {
        "intent": "UPDATE_FARMER",
        "replyTitle": "Update Farmer",
        "assistantReply": "Updating Adarsh Yadav phone number.",
        "farmerName": "Adarsh Yadav",
        "matchedFarmerId": 10,
        "phone": "9876543210"
      }
    """.trimIndent()
    val sampleTools = listOf(
      com.example.data.TractorTool(name = "Cultivator", defaultRate = 600.0),
      com.example.data.TractorTool(name = "Rotavator", defaultRate = 800.0)
    )
    val updateOut = com.example.services.ai.VoiceAiParser.parseJsonToOutcome(
      jsonString = updateJson,
      existingFarmers = farmers,
      userTools = sampleTools,
      defaultTractorId = 1L,
      appLanguage = com.example.utils.AppLanguage.ENGLISH
    )
    assert(updateOut is com.example.services.ai.VoiceParseOutcome.UpdateFarmerParsed)
    val upd = (updateOut as com.example.services.ai.VoiceParseOutcome.UpdateFarmerParsed).draft
    assertEquals(10L, upd.farmerId)
    assertEquals("Chaurahapur", upd.village)
    assertEquals("9876543210", upd.phone)

    // 2. ADD_PAYMENT
    val payJson = """
      {
        "intent": "ADD_PAYMENT",
        "replyTitle": "Payment Entry",
        "assistantReply": "Recording ₹2000 UPI from Adarsh Yadav.",
        "farmerName": "Adarsh Yadav",
        "matchedFarmerId": 10,
        "totalAmount": 2000.0,
        "paymentMethod": "PhonePe UPI"
      }
    """.trimIndent()
    val payOut = com.example.services.ai.VoiceAiParser.parseJsonToOutcome(
      jsonString = payJson,
      existingFarmers = farmers,
      userTools = sampleTools,
      defaultTractorId = 1L,
      appLanguage = com.example.utils.AppLanguage.ENGLISH
    )
    assert(payOut is com.example.services.ai.VoiceParseOutcome.PaymentParsed)
    val pay = (payOut as com.example.services.ai.VoiceParseOutcome.PaymentParsed).draft
    assertEquals(10L, pay.matchedFarmerId)
    assertEquals(2000.0, pay.amount, 0.001)
    assertEquals("UPI", pay.paymentMethod)
    assert(com.example.services.ai.VoiceRecordValidator.validatePaymentForSave(pay, com.example.utils.AppLanguage.ENGLISH) is com.example.services.ai.VoiceValidationResult.Valid)

    // 3. ADD_EXPENSE
    val expJson = """
      {
        "intent": "ADD_EXPENSE",
        "replyTitle": "Diesel Expense",
        "assistantReply": "Recording ₹1500 Diesel expense.",
        "expenseCategory": "diesel fuel",
        "totalAmount": 1500.0,
        "notes": "Petrol pump"
      }
    """.trimIndent()
    val expOut = com.example.services.ai.VoiceAiParser.parseJsonToOutcome(
      jsonString = expJson,
      existingFarmers = farmers,
      userTools = sampleTools,
      defaultTractorId = 1L,
      appLanguage = com.example.utils.AppLanguage.ENGLISH
    )
    assert(expOut is com.example.services.ai.VoiceParseOutcome.ExpenseParsed)
    val exp = (expOut as com.example.services.ai.VoiceParseOutcome.ExpenseParsed).draft
    assertEquals("Diesel", exp.category)
    assertEquals(1500.0, exp.amount, 0.001)
    assert(com.example.services.ai.VoiceRecordValidator.validateExpenseForSave(exp, com.example.utils.AppLanguage.ENGLISH) is com.example.services.ai.VoiceValidationResult.Valid)

    // 4. Hinglish ANSWER_QUERY with followUp1 & followUp2
    val hinglishJson = """
      {
        "intent": "ANSWER_QUERY",
        "replyTitle": "Is Mahine Ki Kamai",
        "assistantReply": "Is mahine aapki total kamai ₹5,000 hui hai aur abhi 1 farmer registered hai.",
        "followUp1": "Kiska bakaya sabse zyada hai?",
        "followUp2": "Diesel ka kharcha kitna hua?"
      }
    """.trimIndent()
    val ansOut = com.example.services.ai.VoiceAiParser.parseJsonToOutcome(
      jsonString = hinglishJson,
      existingFarmers = farmers,
      userTools = sampleTools,
      defaultTractorId = 1L,
      appLanguage = com.example.utils.AppLanguage.ENGLISH
    )
    assert(ansOut is com.example.services.ai.VoiceParseOutcome.QueryAnswered)
    val ans = ansOut as com.example.services.ai.VoiceParseOutcome.QueryAnswered
    assertEquals("Is Mahine Ki Kamai", ans.title)
    assert(ans.answer.contains("₹5,000"))
    assertEquals(2, ans.suggestedFollowUps.size)
  }

  @Test
  fun `voice parser handles manage tool intent and validation`() {
    val addToolJson = """
      {
        "intent": "MANAGE_TOOL",
        "replyTitle": "Add Tool",
        "assistantReply": "Adding Laser Leveler at ₹1200 per bigha.",
        "toolAction": "ADD",
        "toolName": "Laser Leveler",
        "rate": 1200.0,
        "toolBillingType": "AREA"
      }
    """.trimIndent()
    val out = com.example.services.ai.VoiceAiParser.parseJsonToOutcome(
      jsonString = addToolJson,
      existingFarmers = emptyList(),
      userTools = emptyList(),
      defaultTractorId = 1L,
      appLanguage = com.example.utils.AppLanguage.ENGLISH
    )
    assert(out is com.example.services.ai.VoiceParseOutcome.ToolParsed)
    val draft = (out as com.example.services.ai.VoiceParseOutcome.ToolParsed).draft
    assertEquals(com.example.services.ai.VoiceToolAction.ADD, draft.action)
    assertEquals("Laser Leveler", draft.name)
    assertEquals(1200.0, draft.defaultRate, 0.001)
    assert(
      com.example.services.ai.VoiceRecordValidator.validateToolForSave(
        draft = draft,
        existingToolNames = emptyList(),
        appLanguage = com.example.utils.AppLanguage.ENGLISH
      ) is com.example.services.ai.VoiceValidationResult.Valid
    )
  }

  @Test
  fun `user tools support up to 100 tools dynamic default rates and voice suggestions`() {
    val app = ApplicationProvider.getApplicationContext<Application>()
    app.getSharedPreferences("tractor_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    val vm = AppViewModel(app)

    // Initially empty (no hardcoded static work types)
    assertEquals(0, vm.userTools.value.size)

    // Voice suggestions prompt adding a tool when no tools exist
    val emptySuggestions = com.example.services.ai.VoiceSuggestionEngine.buildSuggestions(
      userTools = vm.userTools.value,
      farmers = emptyList(),
      workEntries = emptyList(),
      expenses = emptyList(),
      stats = com.example.ui.viewmodel.DashboardStats(),
      appLanguage = com.example.utils.AppLanguage.ENGLISH
    )
    assert(emptySuggestions.any { it.contains("tool", ignoreCase = true) })

    // Add tool & reject duplicate
    assertEquals(null, vm.addUserTool("Laser Leveler", 1200.0, com.example.data.TractorTool.BILLING_AREA))
    assertNotNull(vm.addUserTool("laser leveler", 1000.0, com.example.data.TractorTool.BILLING_AREA))
    assertEquals(1, vm.userTools.value.size)

    // Batch update default rate (Settings -> Default Rates)
    val levelerId = vm.userTools.value.first().id
    vm.updateUserToolRatesBatch(mapOf(levelerId to 1350.0))
    assertEquals(1350.0, vm.userTools.value.first().defaultRate, 0.001)

    // Fill up to 100 tools and ensure 101st is rejected
    for (i in 2..com.example.data.MAX_USER_TOOLS) {
      assertEquals(null, vm.addUserTool("Custom Tool $i", 500.0 + i))
    }
    assertEquals(100, vm.userTools.value.size)
    assertNotNull(vm.addUserTool("Tool 101", 600.0))

    // Delete a tool
    vm.deleteUserTool(levelerId)
    assertEquals(99, vm.userTools.value.size)
  }
}
