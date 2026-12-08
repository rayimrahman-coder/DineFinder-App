package com.example.dinefinder.ui

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import androidx.activity.ComponentActivity
import androidx.activity.ComponentDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.Fetcher
import coil.request.Options
import com.example.dinefinder.core.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.shadows.ShadowDialog
import org.robolectric.Shadows.shadowOf
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w393dp-h851dp")
class RestaurantProfileMediaTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val restaurant = Restaurant("media-cafe", "Campus Cafe", "Cafe", "", "Labuan", GeoPoint(5.28,115.17),4.5,1,"",0L)
    private val details = RestaurantProfileDetails("https://images.example.test/cafe.jpg", 12, mapOf(5 to 8, 4 to 4, 3 to 0, 2 to 0, 1 to 0),
        emptyList(),
        locationReviewsLink="https://www.google.com/maps/place/Campus+Cafe/data=!9m1!1b1")
    @Volatile private var fetchedImages = 0
    private fun loader(fail: Boolean = false): ImageLoader = ImageLoader.Builder(compose.activity).components {
        add(object : Fetcher.Factory<Any> {
            override fun create(data: Any, options: Options, imageLoader: ImageLoader): Fetcher = object : Fetcher {
                override suspend fun fetch(): DrawableResult {
                    fetchedImages++
                    if (fail) error("Simulated photo failure")
                    return DrawableResult(ColorDrawable(Color.GREEN), false, DataSource.MEMORY)
                }
            }
        })
    }.build()
    @Test fun photoAppearsWithoutReviewsCoordinatesOrHalal() {
        val testLoader = loader()
        compose.setContent { MaterialTheme { RestaurantProfileScreen(restaurant,72.0,false,{}, {}, details=details, imageLoader=testLoader) } }
        compose.waitUntil(5000) { fetchedImages > 0 }
        compose.onNodeWithContentDescription("Photo of Campus Cafe").assertIsDisplayed()
        compose.onNodeWithText("12 reviews").assertDoesNotExist()
        compose.onNodeWithContentDescription("5 stars: 8 reviews").assertDoesNotExist()
        compose.onNodeWithText("Rating breakdown").assertDoesNotExist()
        compose.onNodeWithText("Read reviews").assertDoesNotExist()
        compose.onNodeWithText("Fresh lunch and friendly service.").assertDoesNotExist()
        compose.onNodeWithText("Halal",substring=true).assertDoesNotExist()
        compose.onNodeWithText("5.28",substring=true).assertDoesNotExist()
        compose.onNodeWithText("Start walking navigation").assertIsDisplayed()
    }
    @Test fun reviewDataIsHiddenWhileTheOverallRatingRemainsVisible() {
        val native = details.copy(locationReviewsLink = null, reviews = listOf(
            RestaurantReview("apify-review", "Imported diner", 4, "Fresh lunch and friendly service.")))
        compose.setContent { MaterialTheme { RestaurantProfileScreen(restaurant,72.0,false,{}, {},
            details=native, imageLoader=loader()) } }
        compose.onNodeWithText("Fresh lunch and friendly service.").assertDoesNotExist()
        compose.onNodeWithText("Imported diner").assertDoesNotExist()
        compose.onNodeWithText("Rating", substring = false).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("12 reviews").assertDoesNotExist()
        compose.onNodeWithText("Read reviews").assertDoesNotExist()
        compose.onNodeWithTag("review_web_content").assertDoesNotExist()
        compose.runOnIdle { assertNull(shadowOf(compose.activity).nextStartedActivity) }
    }
    @Test fun menuImagesCanBeOpenedAndClosed() {
        val menu = details.copy(menuImageUrls = listOf(
            "https://images.example.test/menu-1.jpg", "https://images.example.test/menu-2.jpg",
        ))
        compose.setContent { MaterialTheme {
            RestaurantProfileScreen(restaurant, 72.0, false, {}, {}, details = menu, imageLoader = loader())
        } }
        compose.onNodeWithText("Menu").performScrollTo().assertIsDisplayed()
        compose.onNodeWithTag("restaurant_menu_gallery").performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Open menu image 2").assertExists()
        compose.onNodeWithText("2 pages").assertDoesNotExist()
        compose.onNodeWithText("Page 1").assertDoesNotExist()
        compose.onNodeWithContentDescription("Open menu image 1").assertIsDisplayed().performClick()
        compose.onNodeWithContentDescription("Close menu image").assertIsDisplayed()
        compose.onNodeWithContentDescription("Menu image").assertExists()
        compose.onNodeWithText("Page 1 of 2").assertDoesNotExist()
        compose.onNodeWithContentDescription("Previous menu page").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Next menu page").performClick()
        compose.onNodeWithText("Page 2 of 2").assertDoesNotExist()
        compose.onNodeWithContentDescription("Next menu page").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Previous menu page").performClick()
        compose.onNodeWithContentDescription("Previous menu page").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Close menu image").performClick()
        compose.onNodeWithContentDescription("Close menu image").assertDoesNotExist()
    }
    @Test fun missingPhotoShowsFallback() {
        compose.setContent { MaterialTheme { RestaurantProfileScreen(restaurant,72.0,false,{}, {},
            details=RestaurantProfileDetails(reviewCount=12)) } }
        compose.onNodeWithText("Photo not available").assertIsDisplayed()
        compose.onNodeWithText("12 reviews").assertDoesNotExist()
        compose.onNodeWithText("No written reviews available yet").assertDoesNotExist()
    }
    @Test fun failedPhotoStillAllowsNavigation() {
        var navigated = false
        val failedLoader = loader(fail=true)
        compose.setContent { MaterialTheme { RestaurantProfileScreen(restaurant,72.0,false,{}, {navigated=true},
            details=details, imageLoader=failedLoader) } }
        compose.waitUntil(5000) { compose.onAllNodesWithText("Photo couldn't be loaded").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("Retry photo").assertIsDisplayed()
        compose.onNodeWithText("Start walking navigation").performClick()
        compose.runOnIdle { assertTrue(navigated) }
    }
    @Test fun metadataFailureHasRetryAndDoesNotBlockRestaurantProfile() {
        var retried = false
        compose.setContent { MaterialTheme { RestaurantProfileScreen(restaurant,72.0,false,{}, {},
            detailsError="The restaurant photo couldn't be loaded. Please try again.", onRetryDetails={retried=true}) } }
        compose.onNodeWithText("Retry photo").performClick()
        compose.runOnIdle { assertTrue(retried) }
        compose.onNodeWithText("Campus Cafe").assertIsDisplayed()
        compose.onNodeWithText("Start walking navigation").assertIsEnabled()
    }
    @Test
    @Config(sdk=[28],qualifiers="w320dp-h480dp",fontScale=2f)
    fun detailsRemainScrollableOnSmallScreens() {
        val testLoader = loader()
        compose.setContent { MaterialTheme { RestaurantProfileScreen(restaurant,72.0,false,{}, {}, details=details, imageLoader=testLoader) } }
        compose.onNodeWithText("Cuisine").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("12 reviews").assertDoesNotExist()
        compose.onNodeWithText("Read reviews").assertDoesNotExist()
        compose.onNodeWithText("Start walking navigation").assertIsDisplayed()
    }
}
