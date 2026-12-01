package com.garden.planting.lookup;

/** Shared, centrally described labels read from the lookup tables. */
public final class Lookups {

    private Lookups() {
    }

    public record Crop(String code, String name, String variety) {
    }

    public record Method(String code, String label, String description, String guide) {
    }

    public record PlotType(String code, String label, String description) {
    }

    /** Soil texture or bed material, with its shared description and guidance. */
    public record Detail(String code, String label, String description, String guide) {
    }
}
