# Locate Me

## Status

Context and requirements only. The feature has not been implemented.

## Problem and Goal

The customer mobile map currently opens at a configured default/simulated location and has no "Locate Me" control. The mobile app should use device geolocation to center that map on the customer.

## Backend Impact

No backend change is required for basic "Locate Me" behavior. The mobile device can obtain its own coordinates and use them to move the MapLibre camera.

The backend already has location-related domain/configuration for stores and delivery workflows. Do not add a location endpoint, persist customer coordinates, or publish Socket.IO events for this UI feature unless a separate requirement calls for it.

## Cross-Repository Requirements

The mobile app owns the feature implementation:

1. Select a React Native geolocation package compatible with the app.
2. Request platform location permission, including Android `ACCESS_FINE_LOCATION`.
3. Obtain the current location through `Geolocation.getCurrentPosition()` or the selected package's equivalent.
4. Recenter the MapLibre camera using `[longitude, latitude]`.
5. Add a "Locate Me" control and user location marker.
6. Handle permission denial and location errors without representing a configured fallback coordinate as the user's location.
7. Keep the "Locate Me" control available; repeated presses refresh and recenter without hiding the location marker.

Live location following and delivery-partner tracking are optional, separate scope.

Android emulator coordinates come from its configured mock GPS position. Local emulator testing should set that position explicitly; physical devices should use their actual device location.

## Backend Change Policy

Keep the backend unchanged for the basic map locate action. If future requirements introduce location sharing, persistence, or delivery tracking, document the API/event contract and authorization requirements here before implementing backend changes.
