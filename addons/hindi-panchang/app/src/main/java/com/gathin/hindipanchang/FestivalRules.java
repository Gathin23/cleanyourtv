package com.gathin.hindipanchang;

import java.time.LocalDate;
import java.util.List;

/**
 * Evaluates Hindu festival and household Vrat entries for a day using the Purnimanta lunar
 * calendar (North Indian convention), solar ingress flags, and Kaal-window evaluations:
 * <ul>
 *   <li><b>Pradosh Kaal</b> (sunset + 24m): Diwali, Holika Dahan.</li>
 *   <li><b>Nishita Kaal</b> (solar midnight): Mahashivaratri, Sri Krishna Janmashtami.</li>
 *   <li><b>Madhyahna Kaal</b> (solar midday): Ganesh Chaturthi (Bhadrapada Shukla Chaturthi).</li>
 *   <li><b>Solar Ingress</b> (sunset/evening reference): Makar Sankranti, Mesha Sankranti.</li>
 *   <li><b>Udaya Tithi</b> (tithi prevailing at sunrise): remaining lunar festivals and Vrats.</li>
 * </ul>
 */
final class FestivalRules {

    private FestivalRules() {}

    /**
     * Populates {@code hi} and {@code en} festival lists and returns whether any major festival
     * falls on this day. {@code monthIndex} is {@code -1} during an Adhik Maas, suppressing
     * month-keyed festivals while preserving Shravan Somwar Vrat and recurring Vrats.
     */
    static boolean populate(
            LocalDate date, int monthIndex, int monthNameIndex, boolean isShukla, int pakshaTithi, int tithiIndex,
            boolean makarSankranti, boolean meshaSankranti, boolean isDiwaliPradosh, boolean isHolikaPradosh,
            boolean isShivaratriNishita, boolean isJanmashtamiNishita, boolean isGaneshMadhyahna,
            int weekdayIndex, List<String> hi, List<String> en) {
        boolean major = false;

        if (makarSankranti) {
            hi.add("मकर संक्रांति / उत्तरायण");
            en.add("Makar Sankranti / Uttarayan");
            major = true;
        }
        if (date.getMonthValue() == 1 && date.getDayOfMonth() == 13) {
            hi.add("लोहड़ी");
            en.add("Lohri");
        }
        if (meshaSankranti) {
            hi.add("बैसाखी / मेष संक्रांति");
            en.add("Baisakhi / Mesha Sankranti");
            major = true;
        }

        if (monthIndex == 0 && isShukla && pakshaTithi == 1) {
            hi.add("हिंदू नववर्ष · चैत्र नवरात्रि प्रारंभ");
            en.add("Hindu New Year · Chaitra Navratri Begins");
            major = true;
        }
        if (monthIndex == 0 && isShukla && pakshaTithi == 9) {
            hi.add("श्री राम नवमी");
            en.add("Sri Ram Navami");
            major = true;
        }
        if (monthIndex == 0 && tithiIndex == 14) {
            hi.add("हनुमान जयंती · चैत्र पूर्णिमा");
            en.add("Hanuman Jayanti · Chaitra Purnima");
            major = true;
        }
        if (monthIndex == 1 && isShukla && pakshaTithi == 3) {
            hi.add("अक्षय तृतीया (परशुराम जयंती)");
            en.add("Akshaya Tritiya");
            major = true;
        }
        if (monthIndex == 1 && tithiIndex == 14) {
            hi.add("बुद्ध पूर्णिमा · वैशाख पूर्णिमा");
            en.add("Buddha Purnima");
            major = true;
        }
        if (monthIndex == 2 && !isShukla && tithiIndex == 29) {
            hi.add("वट सावित्री व्रत · शनि जयंती");
            en.add("Vat Savitri Vrat · Shani Jayanti");
            major = true;
        }
        if (monthIndex == 2 && isShukla && pakshaTithi == 10) {
            hi.add("गंगा दशहरा");
            en.add("Ganga Dussehra");
            major = true;
        }
        if (monthIndex == 2 && isShukla && pakshaTithi == 11) {
            hi.add("निर्जला एकादशी");
            en.add("Nirjala Ekadashi");
            major = true;
        }
        if (monthIndex == 3 && isShukla && pakshaTithi == 2) {
            hi.add("जगन्नाथ रथयात्रा");
            en.add("Jagannath Rath Yatra");
            major = true;
        }
        if (monthIndex == 3 && isShukla && pakshaTithi == 11) {
            hi.add("देवशयनी आषाढ़ी एकादशी");
            en.add("Devshayani Ekadashi");
            major = true;
        }
        if (monthIndex == 3 && tithiIndex == 14) {
            hi.add("गुरु पूर्णिमा (व्यास पूर्णिमा)");
            en.add("Guru Purnima");
            major = true;
        }
        if (monthIndex == 4 && isShukla && pakshaTithi == 3) {
            hi.add("हरियाली तीज");
            en.add("Hariyali Teej");
            major = true;
        }
        if (monthIndex == 4 && isShukla && pakshaTithi == 5) {
            hi.add("नाग पंचमी");
            en.add("Nag Panchami");
            major = true;
        }
        if (monthIndex == 4 && tithiIndex == 14) {
            hi.add("रक्षा बंधन · श्रावण पूर्णिमा");
            en.add("Raksha Bandhan");
            major = true;
        }
        if (monthNameIndex == 4 && weekdayIndex == 1) {
            hi.add("श्रावण सोमवार व्रत");
            en.add("Shravan Somwar Vrat");
        }
        if (monthIndex == 5 && isJanmashtamiNishita) {
            hi.add("श्री कृष्ण जन्माष्टमी");
            en.add("Sri Krishna Janmashtami");
            major = true;
        }
        if (monthIndex == 5 && isShukla && pakshaTithi == 3) {
            hi.add("हरितालिका तीज");
            en.add("Haritalika Teej");
            major = true;
        }
        if (monthIndex == 5 && isGaneshMadhyahna) {
            hi.add("गणेश चतुर्थी");
            en.add("Ganesh Chaturthi");
            major = true;
        }
        if (monthIndex == 5 && isShukla && pakshaTithi == 14) {
            hi.add("अनंत चतुर्दशी (गणेश विसर्जन)");
            en.add("Anant Chaturdashi");
            major = true;
        }
        if (monthIndex == 6 && !isShukla && pakshaTithi == 1) {
            hi.add("पितृ पक्ष (श्राद्ध) प्रारंभ");
            en.add("Pitru Paksha Begins");
        }
        if (monthIndex == 6 && tithiIndex == 29) {
            hi.add("सर्वपितृ अमावस्या (महालया)");
            en.add("Sarva Pitru Amavasya");
            major = true;
        }
        if (monthIndex == 6 && isShukla && pakshaTithi == 1) {
            hi.add("शारदीय नवरात्रि प्रारंभ (कलश स्थापना)");
            en.add("Sharad Navratri Begins");
            major = true;
        }
        if (monthIndex == 6 && isShukla && pakshaTithi == 8) {
            hi.add("दुर्गा महाष्टमी");
            en.add("Durga Ashtami");
            major = true;
        }
        if (monthIndex == 6 && isShukla && pakshaTithi == 9) {
            hi.add("महानवमी");
            en.add("Maha Navami");
            major = true;
        }
        if (monthIndex == 6 && isShukla && pakshaTithi == 10) {
            hi.add("विजयादशमी (दशहरा)");
            en.add("Vijayadashami (Dussehra)");
            major = true;
        }
        if (monthIndex == 6 && tithiIndex == 14) {
            hi.add("शरद पूर्णिमा (कोजागरी)");
            en.add("Sharad Purnima");
            major = true;
        }
        if (monthIndex == 7 && !isShukla && pakshaTithi == 4) {
            hi.add("करवा चौथ (संकष्टी चतुर्थी)");
            en.add("Karwa Chauth");
            major = true;
        }
        if (monthIndex == 7 && !isShukla && pakshaTithi == 8) {
            hi.add("अहोई अष्टमी");
            en.add("Ahoi Ashtami");
            major = true;
        }
        if (monthIndex == 7 && !isShukla && pakshaTithi == 13) {
            hi.add("धनतेरस (धन्वन्तरि जयंती)");
            en.add("Dhanteras");
            major = true;
        }
        if (monthIndex == 7 && !isShukla && pakshaTithi == 14) {
            hi.add("नरक चतुर्दशी (छोटी दीपावली)");
            en.add("Chhoti Diwali");
            major = true;
        }
        if (monthIndex == 7 && isDiwaliPradosh) {
            hi.add("दीपावली (लक्ष्मी-गणेश पूजन)");
            en.add("Diwali · Lakshmi Puja");
            major = true;
        }
        if (monthIndex == 7 && isShukla && pakshaTithi == 1) {
            hi.add("गोवर्धन पूजा · अन्नकूट");
            en.add("Govardhan Puja · Annakut");
            major = true;
        }
        if (monthIndex == 7 && isShukla && pakshaTithi == 2) {
            hi.add("भाई दूज (यम द्वितीया)");
            en.add("Bhai Dooj");
            major = true;
        }
        if (monthIndex == 7 && isShukla && pakshaTithi == 6) {
            hi.add("छठ महापर्व (सूर्य षष्ठी)");
            en.add("Chhath Puja");
            major = true;
        }
        if (monthIndex == 7 && isShukla && pakshaTithi == 11) {
            hi.add("देवउठनी (प्रबोधिनी) एकादशी · तुलसी विवाह");
            en.add("Devuthani Ekadashi · Tulsi Vivah");
            major = true;
        }
        if (monthIndex == 7 && tithiIndex == 14) {
            hi.add("कार्तिक पूर्णिमा · देव दीपावली · गुरु नानक जयंती");
            en.add("Kartik Purnima · Dev Deepawali");
            major = true;
        }
        if (monthIndex == 8 && isShukla && pakshaTithi == 11) {
            hi.add("गीता जयंती · मोक्षदा एकादशी");
            en.add("Gita Jayanti · Mokshada Ekadashi");
            major = true;
        }
        if (monthIndex == 10 && tithiIndex == 29) {
            hi.add("मौनी अमावस्या");
            en.add("Mauni Amavasya");
            major = true;
        }
        if (monthIndex == 10 && isShukla && pakshaTithi == 5) {
            hi.add("बसंत पंचमी (सरस्वती पूजा)");
            en.add("Basant Panchami · Saraswati Puja");
            major = true;
        }
        if (monthIndex == 11 && isShivaratriNishita) {
            hi.add("महाशिवरात्रि");
            en.add("Maha Shivaratri");
            major = true;
        }
        if (monthIndex == 11 && isHolikaPradosh) {
            hi.add("होलिका दहन");
            en.add("Holika Dahan");
            major = true;
        }
        if (monthIndex == 11 && tithiIndex == 14) {
            hi.add("फाल्गुन पूर्णिमा");
            en.add("Phalguna Purnima");
            major = true;
        }
        if (monthIndex == 0 && !isShukla && pakshaTithi == 1) {
            hi.add("होली (धुलेंडी / रंगोत्सव)");
            en.add("Holi (Dhulandi)");
            major = true;
        }

        // Recurring household Vrats
        if (pakshaTithi == 11 && hi.isEmpty()) {
            hi.add((isShukla ? "शुक्ल " : "कृष्ण ") + "एकादशी व्रत");
            en.add((isShukla ? "Shukla " : "Krishna ") + "Ekadashi Vrat");
        }
        if (pakshaTithi == 13) {
            hi.add("प्रदोष व्रत");
            en.add("Pradosh Vrat");
        }
        if (!isShukla && pakshaTithi == 4 && monthIndex != 7) {
            hi.add("संकष्टी गणेश चतुर्थी व्रत");
            en.add("Sankashti Chaturthi Vrat");
        }
        if (tithiIndex == 14 && hi.isEmpty()) {
            hi.add(PanchangEngine.HINDI_MONTHS_HI[monthNameIndex] + " पूर्णिमा व्रत");
            en.add(PanchangEngine.HINDI_MONTHS_EN[monthNameIndex] + " Purnima Vrat");
        }
        if (tithiIndex == 29 && hi.isEmpty()) {
            hi.add(PanchangEngine.HINDI_MONTHS_HI[monthNameIndex] + " अमावस्या");
            en.add(PanchangEngine.HINDI_MONTHS_EN[monthNameIndex] + " Amavasya");
        }

        return major;
    }
}
