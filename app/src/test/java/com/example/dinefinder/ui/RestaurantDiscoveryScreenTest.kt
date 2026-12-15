package com.example.dinefinder.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import com.example.dinefinder.ui.theme.DineFinderTheme as AppTheme
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.example.dinefinder.core.*
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28], qualifiers = "w393dp-h851dp")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class RestaurantDiscoveryScreenTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()
    private val origin = GeoPoint(5.280285448386224,115.17640486697412)
    private val cafe = Restaurant("cafe", "Cafe UMSKAL", "Food court", "", "",origin,0.0,1,"",0L,isHalal=true)
    private val anjung = cafe.copy(id="anjung",name="Anjung Selera Sungai Pagar",location=GeoPoint(5.28381416215476,115.17329350236913))
    private fun screen(restaurants: List<Restaurant> = listOf(cafe,anjung), onSelect: (Restaurant)->Unit = {}, route: RoutePlan? = null) {
        compose.setContent { AppTheme {
            ScanScreen(origin,340.0,restaurants,route,if(route==null)null else anjung,true,false,null,null,null,false,
                onSelect,{}, {}, {}, {}, {},0.0)
        } }
    }
    private fun state(value:String) = compose.onNodeWithTag("restaurant_discovery_sheet")
        .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,value))
    private fun preview(name:String) {
        compose.waitForIdle()
        val view=compose.activity.window.decorView
        val bitmap=Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file=File("build/reports/previews/discovery-$name.png")
        file.parentFile?.mkdirs()
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG,100,it) }
    }
    private fun labuanScreen(dark: Boolean, select: (Restaurant) -> Unit = {}, refresh: () -> Unit = {}) {
        val location = GeoPoint(5.278673, 115.173800)
        val campus = cafe.copy(name = "UMSKAL CAFE", isHalal = null, location = GeoPoint(5.280326, 115.176333))
        val golfClub = campus.copy(id = "golf", name = "Labuan International Golf Club Restaurant",
            cuisine = "Restaurant", location = GeoPoint(5.275987, 115.171652), rating = 4.4)
        val foodCorner = campus.copy(id = "corner", name = "Food Corner Sg Pagar",
            location = GeoPoint(5.283792, 115.173297), rating = 4.4)
        compose.setContent {
            AppTheme(darkTheme = dark) {
                ScanScreen(location, 25.0, listOf(foodCorner, campus, golfClub), null, null,
                    true, false, null, null, null, false, select, {}, refresh, {}, {}, {}, 0.0)
            }
        }
    }

    @Test
    @Config(sdk = [28], qualifiers = "w393dp-h851dp-xxhdpi")
    fun markerOpensProfileAndListShowsOnlyAvailableRatings() {
        var selected: String? = null
        var refreshed = false
        labuanScreen(dark = false, select = { selected = it.id }, refresh = { refreshed = true })
        compose.onNodeWithText("3 places nearby").assertIsDisplayed()
        compose.onNodeWithText("NE  25°").assertIsDisplayed()
        preview("nearby")
        compose.onNodeWithText("UMSKAL CAFE").performClick()
        compose.runOnIdle { assertEquals("cafe", selected) }
        repeat(2) { compose.onNodeWithContentDescription("Expand restaurants").performClick() }
        state("Expanded")
        compose.onAllNodesWithContentDescription("Rating").assertCountEquals(2)
        compose.onNodeWithText("Halal").assertDoesNotExist()
        compose.onNodeWithText("Labuan International Golf Club Restaurant").assertIsDisplayed()
        preview("places")
        compose.onNodeWithText("Refresh location and search").performClick()
        compose.runOnIdle { assertTrue(refreshed) }
    }

    @Test
    @Config(sdk = [28], qualifiers = "w393dp-h851dp-xxhdpi")
    fun darkModeKeepsCameraAndListAccessibleTogether() {
        labuanScreen(dark = true)
        compose.onNodeWithContentDescription("Expand restaurants").performClick()
        state("Half")
        compose.onNodeWithText("Closest first").assertIsDisplayed()
        compose.onNodeWithText("Demo camera").assertIsDisplayed()
        preview("night")
    }

    @Test fun approvedHeaderHasNoCameraListTabsAndSheetHasFullNames() {
        screen()
        compose.onNodeWithText("Discover nearby").assertIsDisplayed()
        compose.onNodeWithText("Camera",substring=false).assertDoesNotExist()
        compose.onNodeWithText("List",substring=false).assertDoesNotExist()
        compose.onNodeWithContentDescription("Scan checklist").assertIsDisplayed()
        state("Collapsed")
        compose.onNodeWithTag("nearby_restaurant_list").assertDoesNotExist()
        compose.onNodeWithText("Swipe up for restaurants").assertIsDisplayed()
        compose.onNodeWithContentDescription("Expand restaurants").performClick()
        state("Half")
        compose.onAllNodesWithText(anjung.name).filter(hasAnyAncestor(hasTestTag("restaurant_discovery_sheet"))).onFirst().assertIsDisplayed()
        preview("half")
    }
    @Test fun chevronCanExpandMinimiseAndRestoreWithoutDragging() {
        screen()
        compose.onNodeWithContentDescription("Expand restaurants").performClick()
        state("Half")
        compose.onNodeWithContentDescription("Expand restaurants").performClick()
        state("Expanded");preview("expanded")
        compose.onNodeWithContentDescription("Collapse restaurants").performClick()
        state("Collapsed");preview("collapsed")
        compose.onNodeWithText("Swipe up for restaurants").assertIsDisplayed()
        compose.onNodeWithTag("nearby_restaurant_list").assertDoesNotExist()
        compose.onNodeWithContentDescription("Expand restaurants").performClick()
        state("Half")
    }
    @Test fun draggingHeaderCanExpandAndCollapsePanel() {
        screen()
        compose.onNodeWithTag("restaurant_sheet_handle").performTouchInput {
            swipe(start=center,end=Offset(center.x,-450f),durationMillis=500)
        }
        state("Expanded")
        compose.onNodeWithTag("restaurant_sheet_handle").performTouchInput {
            swipe(start=center,end=Offset(center.x,700f),durationMillis=600)
        }
        state("Collapsed")
    }
    @Test fun expandedListCanScrollToOtherRestaurantsAndOpenTheirProfiles() {
        var selected:String?=null
        val records=(0..19).map { cafe.copy(id="r$it",name="Campus Restaurant $it") }
        screen(records,{selected=it.id})
        compose.onNodeWithContentDescription("Expand restaurants").performClick()
        compose.onNodeWithContentDescription("Expand restaurants").performClick()
        compose.onNodeWithTag("nearby_restaurant_list").performScrollToNode(hasText("Campus Restaurant 19"))
        compose.onAllNodesWithText("Campus Restaurant 19").filter(hasAnyAncestor(hasTestTag("restaurant_discovery_sheet"))).onFirst().performClick()
        compose.runOnIdle { assertEquals("r19",selected) }
        state("Expanded")
    }
    @Test fun swipingTheListExpandsPanelBeforeScrollingItsRows() {
        screen((0..19).map { cafe.copy(id="r$it",name="Campus Restaurant $it") })
        compose.onNodeWithContentDescription("Expand restaurants").performClick()
        compose.onNodeWithTag("nearby_restaurant_list").performTouchInput { swipeUp() }
        state("Expanded")
        compose.onNodeWithTag("nearby_restaurant_list").performScrollToNode(hasText("Campus Restaurant 19"))
        compose.onNodeWithTag("nearby_restaurant_list").performTouchInput {
            swipe(start=center,end=Offset(center.x,center.y + 120f),durationMillis=600)
        }
        state("Expanded")
    }

    @Test fun routeGuidanceAndWrittenDirectionsRemainAvailable() {
        screen(route=DemoData.route(origin,anjung.location))
        compose.onNodeWithText("Walking navigation").assertIsDisplayed()
        compose.onNodeWithTag("restaurant_discovery_sheet").assertDoesNotExist()
        compose.onNodeWithContentDescription("Show navigation controls").performClick()
        compose.onNodeWithText("Directions").performScrollTo().performClick()
        compose.onNodeWithText("Walking directions").assertIsDisplayed()
    }
    @Test
    @Config(sdk=[28],qualifiers="w320dp-h480dp",fontScale=2f)
    fun smallScreenWithLargeTextKeepsSheetControlsAndProfilesReachable() {
        screen()
        compose.onNodeWithContentDescription("Expand restaurants").assertIsDisplayed().performClick()
        state("Half")
        compose.onNodeWithContentDescription("Expand restaurants").performClick()
        state("Expanded")
        compose.onNodeWithTag("nearby_restaurant_list").performScrollToNode(hasText(anjung.name))
        compose.onAllNodesWithText(anjung.name).filter(hasAnyAncestor(hasTestTag("restaurant_discovery_sheet"))).onFirst().assertIsDisplayed()
    }
}
