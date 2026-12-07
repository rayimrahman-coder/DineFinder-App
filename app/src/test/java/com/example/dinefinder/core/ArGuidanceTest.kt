package com.example.dinefinder.core

import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class ArGuidanceTest {
    @Test fun straightAheadFollowsTheArCameraForward() {
        assertEquals(0f, localArrowYaw(0.0, -1.0, 0.0), .001f)
        assertEquals(-90f, localArrowYaw(1.0, 0.0, 0.0), .001f)
    }
    @Test fun compassRightAndLeftTurnsAreNotMirroredInArSpace() {
        assertEquals(-90f, localArrowYaw(0.0, -1.0, 90.0), .001f)
        assertEquals(90f, localArrowYaw(0.0, -1.0, -90.0), .001f)
        assertEquals(180f, abs(localArrowYaw(0.0, -1.0, 180.0)), .001f)
    }
    @Test fun cameraWorldRotationAndRouteTurnCombine() {
        assertEquals(-180f, localArrowYaw(1.0, 0.0, 90.0), .001f)
        assertEquals(0f, localArrowYaw(1.0, 0.0, -90.0), .001f)
    }
    @Test fun invalidTrackingCannotProduceAnArrowDirection() {
        assertThrows(IllegalArgumentException::class.java) { localArrowYaw(0.0, 0.0, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { localArrowYaw(Double.NaN, -1.0, 0.0) }
        assertThrows(IllegalArgumentException::class.java) { localArrowYaw(0.0, -1.0, Double.POSITIVE_INFINITY) }
    }
    @Test fun missingHalalMetadataIsNotPresentedAsHalal() {
        val sample = DemoData.restaurants.first().copy(tags = emptyList(), isHalal = null)
        assertEquals("Not provided", sample.halalStatus)
        assertEquals("Halal", sample.copy(isHalal = true).halalStatus)
        assertEquals("Not halal", sample.copy(tags = listOf("HALAL"), isHalal = false).halalStatus)
        assertEquals("Halal", sample.copy(tags = listOf("halal")).halalStatus)
    }
    @Test fun snappedPathEndpointDoesNotConfirmRestaurantArrival() {
        val end = GeoPoint(5.28, 115.17)
        val restaurant = GeoPoint(5.281, 115.17)
        val route = RoutePlan(listOf(GeoPoint(5.279, 115.17), end), emptyList(), 111.0, 90.0)
        val progress = restaurantRouteProgress(end, route, restaurant)
        assertFalse(progress.hasArrived)
        assertTrue(progress.remainingMeters > 100)
        assertTrue(progress.instruction!!.text.contains("mapped path"))
    }
    @Test fun mappedPathMessageStartsWithinTenMetersOfTheRouteEndpoint() {
        val end = GeoPoint(0.0, 0.0)
        val restaurant = GeoPoint(0.001, 0.0)
        val route = RoutePlan(listOf(GeoPoint(-0.001, 0.0), end), emptyList(), 111.0, 90.0)
        val outside = restaurantRouteProgress(GeoPoint(-0.000091, 0.0), route, restaurant)
        val inside = restaurantRouteProgress(GeoPoint(-0.000089, 0.0), route, restaurant)

        assertFalse(outside.instruction?.text.orEmpty().contains("mapped path"))
        assertTrue(inside.instruction?.text.orEmpty().contains("mapped path"))
        assertFalse(inside.hasArrived)
    }
    @Test fun arrivalAlertStartsWithinFiveMetersOfTheRestaurant() {
        val restaurant = GeoPoint(0.0, 0.0)
        val route = RoutePlan(listOf(GeoPoint(-0.001, 0.0), restaurant), emptyList(), 111.0, 90.0)
        val justOutside = GeoPoint(-0.0000455, 0.0) // Approximately 5.06 m away.
        val justInside = GeoPoint(-0.0000444, 0.0) // Approximately 4.94 m away.

        val approaching = restaurantRouteProgress(justOutside, route, restaurant)
        assertFalse(approaching.hasArrived)
        assertNotEquals("arrival", navigationVoiceCue(approaching, null, "Cafe UMSKAL").key)

        val arrived = restaurantRouteProgress(justInside, route, restaurant)
        assertTrue(arrived.hasArrived)
        assertEquals("arrival", navigationVoiceCue(arrived, null, "Cafe UMSKAL").key)
    }
    @Test fun actualRestaurantCoordinatesConfirmArrivalEvenWhenPathIsSnappedAway() {
        val end = GeoPoint(5.28, 115.17)
        val restaurant = GeoPoint(5.281, 115.17)
        val route = RoutePlan(listOf(GeoPoint(5.279, 115.17), end), emptyList(), 111.0, 90.0)
        assertTrue(restaurantRouteProgress(restaurant, route, restaurant).hasArrived)
        assertEquals(0.0, restaurantRouteProgress(restaurant, route, restaurant).remainingMeters, .001)
    }
}
