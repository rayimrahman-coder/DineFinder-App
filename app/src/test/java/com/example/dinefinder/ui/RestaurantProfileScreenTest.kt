package com.example.dinefinder.ui

import android.content.Context
import androidx.activity.ComponentActivity
import com.example.dinefinder.ui.theme.DineFinderTheme as AppTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.dinefinder.core.GeoPoint
import com.example.dinefinder.core.Restaurant
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w393dp-h851dp")
class RestaurantProfileScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val restaurant = Restaurant("profile-test", "Cafe UMSKAL", "Food court", "Local meals on campus", "UMS Labuan International Campus",
        GeoPoint(5.280285, 115.176405), 4.6, 1, "", 0L, tags = listOf("HALAL"), isHalal = true)
    private fun show(busy: Boolean = false, rating: Double = restaurant.rating, navigate: () -> Unit = {}, close: () -> Unit = {}, openingHours: String = restaurant.openingHours) {
        compose.activity.getSharedPreferences("dinefinder_saved_restaurants", Context.MODE_PRIVATE).edit().clear().commit()
        compose.setContent { AppTheme { RestaurantProfileScreen(restaurant.copy(rating = rating, openingHours = openingHours), 72.0, busy, close, navigate) } }
    }
    @Test fun profileShowsRealDetailsWithoutCoordinatesOrHalalLabels() {
        show()
        compose.onNodeWithText(restaurant.name).assertIsDisplayed()
        compose.onNodeWithText("72 m away").assertIsDisplayed()
        compose.onNodeWithText("Cuisine").assertIsDisplayed()
        compose.onNodeWithText("Food court").assertIsDisplayed()
        compose.onNodeWithText("Rating").assertIsDisplayed()
        compose.onNodeWithText(String.format(java.util.Locale.getDefault(), "%.1f / 5", 4.6)).assertIsDisplayed()
        compose.onNodeWithText("Halal", substring = true, ignoreCase = true).assertDoesNotExist()
        compose.onNodeWithText("5.280285", substring = true).assertDoesNotExist()
        compose.onNodeWithText("115.176405", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Local meals on campus").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Location", substring = false).performScrollTo().assertIsDisplayed()
    }
    @Test fun darkModeKeepsDistanceAndFavouriteVisibleWhenReadingHours() {
        compose.setContent { AppTheme(darkTheme = true) {
            RestaurantProfileScreen(restaurant.copy(openingHours = "Monday: 7 AM to 10 PM"), 72.0, false, {}, {})
        } }
        compose.onNodeWithContentDescription("Share restaurant images").assertIsDisplayed()
        compose.onNodeWithText("Monday").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("72 m away").assertIsDisplayed()
        compose.onNodeWithContentDescription("Save restaurant").assertIsDisplayed()
        compose.onNodeWithText("Start walking navigation").assertIsDisplayed()
    }

    @Test fun navigationCloseAndSavingUseWorkingActions() {
        var navigated = false
        var closed = false
        show(navigate = { navigated = true }, close = { closed = true })
        compose.onNodeWithContentDescription("Save restaurant").performClick()
        compose.onNodeWithContentDescription("Remove from saved restaurants").assertIsDisplayed()
        compose.runOnIdle { assertTrue(compose.activity.getSharedPreferences("dinefinder_saved_restaurants", Context.MODE_PRIVATE).getBoolean(restaurant.id, false)) }
        compose.onNodeWithText("Start walking navigation").performClick()
        compose.runOnIdle { assertTrue(navigated) }
        compose.onNodeWithContentDescription("Back to restaurants").performClick()
        compose.runOnIdle { assertTrue(closed) }
    }
    @Test fun uploadControlExplainsSignInForGuests() {
        show()
        compose.onNodeWithContentDescription("Share restaurant images").performClick()
        compose.onNodeWithText("Switch from guest mode", substring = true).assertExists()
        compose.onNodeWithText("Add menu image").assertDoesNotExist()
    }

    @Test fun signedInUsersCanChooseTheMenuUploadAction() {
        var menu: Boolean? = null
        compose.setContent { AppTheme {
            RestaurantProfileScreen(restaurant, 72.0, false, {}, {}, onAddImage = { menu = it })
        } }
        compose.onNodeWithContentDescription("Share restaurant images").performClick()
        compose.onNodeWithText("Add restaurant photo").assertExists()
        compose.onNodeWithText("Add menu image").performClick()
        compose.runOnIdle { assertEquals(true, menu) }
    }
    @Test fun busyRoutePreventsDuplicateNavigationRequests() {
        show(busy = true, rating = 0.0)
        compose.onNodeWithText("Not rated").assertIsDisplayed()
        compose.onNodeWithText("Finding walking route…").assertIsDisplayed().assertIsNotEnabled()
    }
    @Test fun openingHoursSeparateDaysAndTimesAndPreserveNotes() {
        show(openingHours = "Monday: 6:30 AM to 8:00 PM\nTuesday: Closed\nHoliday hours may vary")
        compose.onNodeWithText("Monday").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("6:30 AM to 8:00 PM").assertIsDisplayed()
        compose.onNodeWithText("Tuesday").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Closed").assertIsDisplayed()
        compose.onNodeWithText("Holiday hours may vary").performScrollTo().assertIsDisplayed()
    }
    @Test
    @Config(sdk = [28], qualifiers = "w320dp-h480dp", fontScale = 2f)
    fun smallScreenKeepsNavigationAvailableAndDetailsScrollable() {
        show()
        compose.onNodeWithText("Start walking navigation").assertIsDisplayed()
        compose.onNodeWithText("Opening hours").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Back to restaurants").assertIsDisplayed()
    }
}
