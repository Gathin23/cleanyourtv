package com.jainpanchang.tv;

/**
 * Places for sunrise (the udaya tithi depends on it). Times are shown in the TV's own time zone,
 * so pick the city you live in. Add a row here for a place that is missing.
 */
final class Cities {
    private Cities() {}

    static final String[] NAMES = {
        // India
        "Agra", "Ahmedabad", "Ajmer", "Belagavi", "Bengaluru", "Bhopal", "Chennai", "Delhi",
        "Firozabad", "Guwahati", "Hyderabad", "Indore", "Jabalpur", "Jaipur", "Kolhapur", "Kolkata",
        "Kota", "Lucknow", "Meerut", "Mumbai", "Muzaffarnagar", "Nagpur", "Palitana", "Patna",
        "Pune", "Raipur", "Rajkot", "Sagar", "Shravanabelagola", "Surat", "Udaipur", "Vadodara",
        // Abroad
        "Antwerp", "Chicago", "Dubai", "Leicester", "London", "Nairobi", "New Jersey", "New York",
        "San Francisco", "Singapore", "Sydney", "Toronto",
    };

    static final double[][] LATLON = {
        {27.18, 78.01}, {23.02, 72.57}, {26.45, 74.64}, {15.85, 74.50}, {12.97, 77.59}, {23.26, 77.41},
        {13.08, 80.27}, {28.61, 77.21}, {27.15, 78.40}, {26.14, 91.74}, {17.39, 78.49}, {22.72, 75.86},
        {23.18, 79.95}, {26.91, 75.79}, {16.70, 74.24}, {22.57, 88.36}, {25.21, 75.86}, {26.85, 80.95},
        {28.98, 77.71}, {19.08, 72.88}, {29.47, 77.70}, {21.15, 79.09}, {21.52, 71.82}, {25.59, 85.14},
        {18.52, 73.86}, {21.25, 81.63}, {22.30, 70.80}, {23.84, 78.74}, {12.86, 76.49}, {21.17, 72.83},
        {24.58, 73.71}, {22.31, 73.18},
        {51.22, 4.40}, {41.88, -87.63}, {25.20, 55.27}, {52.64, -1.13}, {51.51, -0.13}, {-1.29, 36.82},
        {40.52, -74.41}, {40.71, -74.01}, {37.77, -122.42}, {1.35, 103.82}, {-33.87, 151.21}, {43.65, -79.38},
    };

    static int indexOf(String name) {
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i;
        return -1;
    }
}
