package model.networks;

public enum IndicatorState {
    ON, OFF, IDLE, ACTIVE, ERROR;

    public java.awt.Color getColor() {
        switch (this) {
            case ON:
                return java.awt.Color.CYAN;
            case OFF:
                return new java.awt.Color(60, 60, 60);
            case IDLE:
                return new java.awt.Color(80, 120, 80); // Green-ish for idle
            case ACTIVE:
                return java.awt.Color.ORANGE; // Orange for active processing
            case ERROR:
                return java.awt.Color.RED; // Red for error/offline state
            default:
                return java.awt.Color.GRAY;
        }
    }
}