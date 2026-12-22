package io.aeroengines;

/** All the balance numbers live here. */
public enum EngineType {
    //            id             maxRpm  capacity/cyl  mB/s/cyl  cylinders: start, max, per segment, max segments
    INLINE(       "inline",        192,   4f,           1.0,      4, 4, 4, 3),
    BOXER(        "boxer",         128,   4f,           0.8,      2, 2, 2, 3),
    V_BANK(       "v_bank",        224,   4f,           1.0,      6, 6, 6, 3),
    A_BANK(       "a_bank",        208,   4f,           1.0,      6, 6, 6, 3),
    RADIAL(       "radial",        160,   5f,           1.0,      3, 9, 0, 1),
    LARGE_RADIAL( "large_radial",  128,   6f,           1.5,      7, 28, 0, 1),
    ROTARY(       "rotary",        112,   5f,           1.2,      3, 9, 0, 1),
    TURBOPROP(    "turboprop",     256,   96f,          30.0,     1, 1, 1, 1);

    public final String id;
    public final int maxRpm;
    public final float capacityPerCylinder;
    public final double fuelPerCylinder;
    public final int startCylinders, maxCylinders, cylindersPerSegment, maxSegments;

    EngineType(String id, int maxRpm, float capacity, double fuel, int start, int max, int perSegment, int segments) {
        this.id = id;
        this.maxRpm = maxRpm;
        this.capacityPerCylinder = capacity;
        this.fuelPerCylinder = fuel;
        this.startCylinders = start;
        this.maxCylinders = max;
        this.cylindersPerSegment = perSegment;
        this.maxSegments = segments;
    }

    public boolean takesPistons() {
        return maxCylinders > startCylinders;
    }
}
