package com.example

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.rules.IngredientRulesRepository
import com.example.ui.theme.IsItHalalTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun `app name and offline rules database load correctly`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    assertEquals("IsItHalal", context.getString(R.string.app_name))

    val repo = IngredientRulesRepository(context)
    val rules = repo.getRules()
    assertTrue("Expected bundled ruleset to contain at least 30 rules", rules.size >= 30)
    assertTrue(rules.any { it.eNumber == "E120" })
    assertTrue(rules.any { it.eNumber == "E471" })
  }

  @Test
  fun `manifest does not request internet permission`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pkgInfo =
      context.packageManager.getPackageInfo(
        context.packageName,
        PackageManager.GET_PERMISSIONS,
      )
    val permissions = pkgInfo.requestedPermissions?.toList().orEmpty()
    assertFalse(
      "App must not declare INTERNET permission",
      permissions.contains(Manifest.permission.INTERNET),
    )
    assertTrue(
      "App should declare CAMERA permission",
      permissions.contains(Manifest.permission.CAMERA),
    )
  }

  @Test
  fun `home screen renders primary entry points`() {
    composeTestRule.setContent {
      IsItHalalTheme {
        IsItHalalApp()
      }
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("scan_camera_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("pick_gallery_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_search_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("quick_paste_button").assertIsDisplayed()
  }
}
