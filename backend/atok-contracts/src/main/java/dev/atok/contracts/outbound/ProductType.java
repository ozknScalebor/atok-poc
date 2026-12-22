package dev.atok.contracts.outbound;

/** Products that ATOK provides to AYDES (EK-1 C.4) and how each is delivered. */
public enum ProductType {
    CURRENT_LOCATION(DeliveryMode.SERVE),
    LOCATION_HISTORY(DeliveryMode.SERVE),
    SYMBOL(DeliveryMode.PUSH),
    TACTICAL_DRAWING(DeliveryMode.PUSH),
    TASK(DeliveryMode.PUSH),
    GEOFENCE_ALERT(DeliveryMode.PUSH),
    MEDIA(DeliveryMode.PUSH),
    ANALYSIS_RESULT(DeliveryMode.PUSH),
    OPERATION_SUMMARY(DeliveryMode.PUSH);

    private final DeliveryMode deliveryMode;

    ProductType(DeliveryMode deliveryMode) {
        this.deliveryMode = deliveryMode;
    }

    public DeliveryMode deliveryMode() {
        return deliveryMode;
    }
}
