package io.github.magicdude4eva.orrery;

/** The bright stars, by constellation: right ascension in hours, declination in degrees, magnitude (J2000). */
final class Stars {

    private Stars() { }

    /** Name|German name|lines as pairs of star numbers|stars "ra dec mag [name]". */
    static final String[] SKY = {
            "Ursa Major|Großer Bär|01 12 23 30 34 45 56|11.062 61.75 1.8 Dubhe,11.031 56.38 2.4,11.897 53.69 2.4,12.257 57.03 3.3,12.900 55.96 1.8 Alioth,13.399 54.93 2.2 Mizar,13.792 49.31 1.9",
            "Ursa Minor|Kleiner Bär|01 12 23 34 45 56 63|2.530 89.26 2.0 Polaris,17.537 86.59 4.4,16.766 82.04 4.2,15.734 77.79 4.3,14.845 74.16 2.1 Kochab,15.345 71.83 3.0,16.292 75.76 5.0",
            "Cassiopeia|Kassiopeia|01 12 23 34|.153 59.15 2.3,.675 56.54 2.2 Schedar,.945 60.72 2.5,1.430 60.24 2.7,1.907 63.67 3.4",
            "Cepheus|Kepheus|01 12 23 34 40 13|21.310 62.59 2.5,21.478 70.56 3.2,23.656 77.63 3.2,22.828 66.20 3.5,22.181 58.20 3.4",
            "Cygnus|Schwan|01 12 13 14|20.690 45.28 1.25 Deneb,20.370 40.26 2.2,20.770 33.97 2.5,19.750 45.13 2.9,19.512 27.96 3.1 Albireo",
            "Lyra|Leier|03 34 42 21 13|18.616 38.78 .03 Vega,18.835 33.36 3.5,18.982 32.69 3.3,18.746 37.61 4.3,18.908 36.90 4.2",
            "Aquila|Adler|10 02 03 34 35 36|19.846 8.87 .8 Altair,19.771 10.61 2.7,19.922 6.41 3.7,19.425 3.11 3.4,19.090 13.86 3.0,20.188 -.82 3.2,19.104 -4.88 3.4",
            "Orion|Orion|02 27 70 26 65 54 40 43 61 13|5.919 7.41 .5 Betelgeuse,5.242 -8.20 .1 Rigel,5.419 6.35 1.6 Bellatrix,5.796 -9.67 2.1,5.679 -1.94 1.8,5.604 -1.20 1.7,5.533 -.30 2.2,5.585 9.93 3.4",
            "Taurus|Stier|02 03 34 35 41|4.599 16.51 .9 Aldebaran,5.438 28.61 1.65,5.627 21.14 3.0,4.330 15.63 3.7,4.477 19.18 3.5,4.011 12.49 3.5",
            "Pleiades|Plejaden||3.791 24.11 2.9,3.819 24.05 3.6,3.748 24.11 3.7,3.763 24.37 3.9,3.772 23.95 4.2,3.753 24.47 4.3",
            "Auriga|Fuhrmann|01 12 23 34 40|5.278 46.00 .1 Capella,5.992 44.95 1.9,5.995 37.21 2.6,4.950 33.17 2.7,5.033 43.82 3.0",
            "Gemini|Zwillinge|01 03 34 45 16 67 72|7.577 31.89 1.6 Castor,7.755 28.03 1.1 Pollux,6.629 16.40 1.9,6.732 25.13 3.0,6.383 22.51 2.9,6.248 22.51 3.3,7.335 21.98 3.5,7.068 20.57 3.8",
            "Canis Major|Großer Hund|01 03 32 34|6.752 -16.72 -1.46 Sirius,6.378 -17.96 2.0,6.977 -28.97 1.5,7.140 -26.39 1.8,7.402 -29.30 2.4",
            "Canis Minor|Kleiner Hund|01|7.655 5.22 .4 Procyon,7.453 8.29 2.9",
            "Leo|Löwe|01 12 23 34 45 26 67 70 68 78|10.139 11.97 1.4 Regulus,10.122 16.76 3.5,10.333 19.84 2.0,10.278 23.42 3.4,9.879 26.01 3.9,9.764 23.77 3.0,11.235 20.52 2.6,11.237 15.43 3.3,11.818 14.57 2.1 Denebola",
            "Virgo|Jungfrau|05 53 31 32 16 64|13.420 -11.16 1.0 Spica,12.694 -1.45 2.7,13.036 10.96 2.8,12.927 3.40 3.4,11.845 1.76 3.6,13.578 -.60 3.4,12.332 -.67 3.9",
            "Boötes|Bärenhüter|01 12 23 34 45 50 06|14.261 19.18 -.05 Arcturus,14.750 27.07 2.4,15.258 33.31 3.5,15.032 40.39 3.5,14.535 38.31 3.0,14.530 30.37 3.6,13.911 18.40 2.7",
            "Corona Borealis|Nördliche Krone|31 10 02 24|15.578 26.71 2.2 Alphecca,15.464 29.11 3.7,15.712 26.30 3.8,15.549 31.36 4.1,15.960 26.88 4.1",
            "Scorpius|Skorpion|20 12 23 04 45 56|16.490 -26.43 1.0 Antares,16.091 -19.81 2.6,16.006 -22.62 2.3,15.981 -26.11 2.9,16.598 -28.22 2.8,16.836 -34.29 2.3,17.560 -37.10 1.6",
            "Sagittarius|Schütze|02 23 35 51 16 64 45 40 72 70|18.403 -34.38 1.8,18.921 -26.30 2.0 Nunki,18.350 -29.83 2.7,18.466 -25.42 2.8,19.043 -29.88 2.6,18.761 -26.99 3.2,19.116 -27.67 3.3,18.097 -30.42 3.0",
            "Pegasus|Pegasus|01 02 04 45 53 16|23.079 15.21 2.5 Markab,23.063 28.08 2.4,.220 15.18 2.8,21.736 9.88 2.4 Enif,22.691 10.83 3.4,22.170 6.20 3.5,22.717 30.22 2.9",
            "Andromeda|Andromeda|03 31 12|.140 29.09 2.1 Alpheratz,1.162 35.62 2.05,2.065 42.33 2.1,.655 30.86 3.3",
            "Perseus|Perseus|02 03 34 45 01|3.405 49.86 1.8 Mirfak,3.136 40.96 2.1 Algol,3.080 53.51 2.9,3.715 47.79 3.0,3.964 40.01 2.9,3.902 31.88 2.85",
            "Aries|Widder|01 12|2.120 23.46 2.0 Hamal,1.911 20.81 2.6,1.892 19.29 3.9",
            "Hercules|Herkules|01 12 23 34 41 45|16.504 21.49 2.8,16.688 31.60 2.8,16.715 38.92 3.5,17.251 36.81 3.2,17.005 30.93 3.9,17.251 24.84 3.1",
            "Ophiuchus|Schlangenträger|03 35 51 12 24 40|17.582 12.56 2.1 Rasalhague,16.619 -10.57 2.6,17.173 -15.72 2.4,16.961 9.38 3.2,17.724 4.57 2.8,16.239 -3.69 2.7",
            "Draco|Drache|01 13 32 20 24 45 56 67 78 89|17.943 51.49 2.2 Eltanin,17.507 52.30 2.8,17.892 56.87 3.7,17.537 55.17 4.9,19.209 67.66 3.1,18.351 72.73 3.6,17.146 65.71 3.2,16.400 61.51 2.7,15.416 58.97 3.3,14.073 64.38 3.7",
            "Delphinus|Delphin|01 12 23 30 04|20.626 14.60 3.6,20.661 15.91 3.8,20.777 16.12 4.3,20.724 15.07 4.4,20.554 11.30 4.0",
            "Corvus|Rabe|02 21 13 30|12.263 -17.54 2.6,12.573 -23.40 2.65,12.498 -16.52 2.9,12.169 -22.62 3.0",
            "Libra|Waage|01|14.848 -16.04 2.75,15.283 -9.38 2.6",
            "Capricornus|Steinbock|12 20|21.784 -16.13 2.9,20.350 -14.78 3.1,20.301 -12.54 3.6",
            "Aquarius|Wassermann|01|21.526 -5.57 2.9,22.096 -.32 2.95",
            "Lepus|Hase|01|5.545 -17.82 2.6,5.471 -20.76 2.8",
            "Crux|Kreuz des Südens|02 13|12.443 -63.10 .8 Acrux,12.795 -59.69 1.25,12.519 -57.11 1.6,12.252 -58.75 2.8",
            "|||22.961 -29.62 1.2 Fomalhaut,.727 -17.99 2.0,3.038 4.09 2.5,9.460 -8.66 2.0 Alphard,12.934 38.32 2.9",
            "|||6.399 -52.70 -.7 Canopus,1.629 -57.24 .5 Achernar,14.064 -60.37 .6,14.660 -60.83 -.3 Rigil Kentaurus,20.427 -56.74 1.9 Peacock,22.137 -46.96 1.7"};

    /** The constellation's Portuguese name; an empty name (stars without a figure) stays empty. */
    static String portuguese(String english) {
        switch (english) {
            case "Ursa Major": return "Ursa Maior";
            case "Ursa Minor": return "Ursa Menor";
            case "Cepheus": return "Cefeu";
            case "Cygnus": return "Cisne";
            case "Lyra": return "Lira";
            case "Aquila": return "Águia";
            case "Orion": return "Órion";
            case "Taurus": return "Touro";
            case "Pleiades": return "Plêiades";
            case "Auriga": return "Cocheiro";
            case "Gemini": return "Gêmeos";
            case "Canis Major": return "Cão Maior";
            case "Canis Minor": return "Cão Menor";
            case "Leo": return "Leão";
            case "Virgo": return "Virgem";
            case "Boötes": return "Boieiro";
            case "Corona Borealis": return "Coroa Boreal";
            case "Scorpius": return "Escorpião";
            case "Sagittarius": return "Sagitário";
            case "Pegasus": return "Pégaso";
            case "Andromeda": return "Andrômeda";
            case "Perseus": return "Perseu";
            case "Aries": return "Áries";
            case "Hercules": return "Hércules";
            case "Ophiuchus": return "Ofiúco";
            case "Draco": return "Dragão";
            case "Delphinus": return "Golfinho";
            case "Corvus": return "Corvo";
            case "Capricornus": return "Capricórnio";
            case "Aquarius": return "Aquário";
            case "Lepus": return "Lebre";
            case "Crux": return "Cruzeiro do Sul";
            default: return english;
        }
    }
}
