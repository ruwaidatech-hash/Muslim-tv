package com.majnioui.tv.setup.engine;

/** A city for Prayer Times: where the TV is, picked on the phone. */
public final class City {
    public final double lat, lon;
    public final String country, name;

    public City(double lat, double lon, String country, String name) {
        this.lat = lat;
        this.lon = lon;
        this.country = country == null ? "" : country.toUpperCase(java.util.Locale.ROOT);
        this.name = name;
    }

    /** The am start extras Prayer Times reads; the name single-quoted for the TV's shell. */
    public String extras() {
        String n = name.replace("'", "\u2019").replaceAll("[\\p{Cntrl}]", " ");
        return String.format(java.util.Locale.ROOT, " --es city_lat %.4f --es city_lon %.4f", lat, lon)
                + (country.matches("[A-Z]{2}") ? " --es city_cc " + country : "")
                + " --es city_name '" + n + "'";
    }

    /** Where the Islamic month usually starts a day after Saudi Arabia's, by local moon sighting. */
    public int hijriOffset() {
        return country.matches("BD|PK|IN") ? -1 : 0;
    }
}
