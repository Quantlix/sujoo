package com.quantlix.sujoo.core.cities

/** A place prayer times are computed for. [id] is part of every prayer-instance id, so it never changes. */
class City(
    val id: String,
    val name: String,
    val country: String,
    val lat: Double,
    val lon: Double,
    val zone: Zone,
) {
    val countryName get() = COUNTRIES[country] ?: country
}

val COUNTRIES =
    mapOf(
        "PK" to "Pakistan",
        "IN" to "India",
        "BD" to "Bangladesh",
        "AF" to "Afghanistan",
        "ID" to "Indonesia",
        "SG" to "Singapore",
        "MY" to "Malaysia",
        "PH" to "Philippines",
        "TH" to "Thailand",
        "VN" to "Vietnam",
        "LK" to "Sri Lanka",
        "NP" to "Nepal",
        "MM" to "Myanmar",
        "TR" to "Türkiye",
        "AE" to "United Arab Emirates",
        "SA" to "Saudi Arabia",
        "QA" to "Qatar",
        "OM" to "Oman",
        "BH" to "Bahrain",
        "JO" to "Jordan",
        "IQ" to "Iraq",
        "KW" to "Kuwait",
        "EG" to "Egypt",
        "IR" to "Iran",
        "UZ" to "Uzbekistan",
        "AZ" to "Azerbaijan",
        "GE" to "Georgia",
        "AM" to "Armenia",
        "KE" to "Kenya",
        "NG" to "Nigeria",
        "ZA" to "South Africa",
        "GB" to "United Kingdom",
        "FR" to "France",
        "DE" to "Germany",
        "ES" to "Spain",
        "IT" to "Italy",
        "NL" to "Netherlands",
        "CH" to "Switzerland",
        "PT" to "Portugal",
        "SE" to "Sweden",
        "PL" to "Poland",
        "GR" to "Greece",
        "FI" to "Finland",
        "UA" to "Ukraine",
        "RO" to "Romania",
        "RU" to "Russia",
        "US" to "United States",
        "CA" to "Canada",
        "MX" to "Mexico",
        "BR" to "Brazil",
        "AU" to "Australia",
        "JP" to "Japan",
        "KR" to "South Korea",
        "CN" to "China",
        "HK" to "Hong Kong",
        "TW" to "Taiwan",
    )

// Each rule is the zone's POSIX TZ string; ZoneOracleTest (jvmTest) checks them all against java.time.
private val EU_ON = Switch(3, 5, 0, 120) // M3.5.0, standard +1
private val EU_OFF = Switch(10, 5, 0, 180) // M10.5.0/3, standard +1
private val EU2_ON = Switch(3, 5, 0, 180) // M3.5.0, standard +2
private val EU2_OFF = Switch(10, 5, 0, 240) // M10.5.0/3, standard +2
private val UK_ON = Switch(3, 5, 0, 60) // GMT0BST,M3.5.0/1
private val UK_OFF = Switch(10, 5, 0, 120) // M10.5.0
private val US_ON = Switch(3, 2, 0, 120) // M3.2.0
private val US_OFF = Switch(11, 1, 0, 120) // M11.1.0
private val AU_ON = Switch(10, 1, 0, 120) // M10.1.0
private val AU_OFF = Switch(4, 1, 0, 180) // M4.1.0/3

private val KARACHI = Zone("Asia/Karachi", 300)
private val KOLKATA = Zone("Asia/Kolkata", 330)
private val DHAKA = Zone("Asia/Dhaka", 360)
private val KABUL = Zone("Asia/Kabul", 270)
private val JAKARTA = Zone("Asia/Jakarta", 420)
private val SINGAPORE = Zone("Asia/Singapore", 480)
private val KUALA_LUMPUR = Zone("Asia/Kuala_Lumpur", 480)
private val MANILA = Zone("Asia/Manila", 480)
private val BANGKOK = Zone("Asia/Bangkok", 420)
private val HO_CHI_MINH = Zone("Asia/Ho_Chi_Minh", 420)
private val COLOMBO = Zone("Asia/Colombo", 330)
private val KATHMANDU = Zone("Asia/Kathmandu", 345)
private val YANGON = Zone("Asia/Yangon", 390)
private val ISTANBUL = Zone("Europe/Istanbul", 180)
private val DUBAI = Zone("Asia/Dubai", 240)
private val RIYADH = Zone("Asia/Riyadh", 180)
private val DOHA = Zone("Asia/Qatar", 180)
private val MUSCAT = Zone("Asia/Muscat", 240)
private val BAHRAIN = Zone("Asia/Bahrain", 180)
private val AMMAN = Zone("Asia/Amman", 180)
private val BAGHDAD = Zone("Asia/Baghdad", 180)
private val KUWAIT = Zone("Asia/Kuwait", 180)
private val CAIRO = Zone("Africa/Cairo", 120, Switch(4, 5, 5, 0), Switch(10, 5, 4, 1440))
private val TEHRAN = Zone("Asia/Tehran", 210)
private val TASHKENT = Zone("Asia/Tashkent", 300)
private val BAKU = Zone("Asia/Baku", 240)
private val TBILISI = Zone("Asia/Tbilisi", 240)
private val YEREVAN = Zone("Asia/Yerevan", 240)
private val NAIROBI = Zone("Africa/Nairobi", 180)
private val LAGOS = Zone("Africa/Lagos", 60)
private val JOHANNESBURG = Zone("Africa/Johannesburg", 120)
private val LONDON = Zone("Europe/London", 0, UK_ON, UK_OFF)
private val PARIS = Zone("Europe/Paris", 60, EU_ON, EU_OFF)
private val BERLIN = Zone("Europe/Berlin", 60, EU_ON, EU_OFF)
private val MADRID = Zone("Europe/Madrid", 60, EU_ON, EU_OFF)
private val ROME = Zone("Europe/Rome", 60, EU_ON, EU_OFF)
private val AMSTERDAM = Zone("Europe/Amsterdam", 60, EU_ON, EU_OFF)
private val LISBON = Zone("Europe/Lisbon", 0, UK_ON, UK_OFF)
private val STOCKHOLM = Zone("Europe/Stockholm", 60, EU_ON, EU_OFF)
private val WARSAW = Zone("Europe/Warsaw", 60, EU_ON, EU_OFF)
private val ATHENS = Zone("Europe/Athens", 120, EU2_ON, EU2_OFF)
private val HELSINKI = Zone("Europe/Helsinki", 120, EU2_ON, EU2_OFF)
private val KYIV = Zone("Europe/Kyiv", 120, EU2_ON, EU2_OFF)
private val BUCHAREST = Zone("Europe/Bucharest", 120, EU2_ON, EU2_OFF)
private val MOSCOW = Zone("Europe/Moscow", 180)
private val NEW_YORK = Zone("America/New_York", -300, US_ON, US_OFF)
private val DETROIT = Zone("America/Detroit", -300, US_ON, US_OFF)
private val CHICAGO = Zone("America/Chicago", -360, US_ON, US_OFF)
private val DENVER = Zone("America/Denver", -420, US_ON, US_OFF)
private val PHOENIX = Zone("America/Phoenix", -420)
private val LOS_ANGELES = Zone("America/Los_Angeles", -480, US_ON, US_OFF)
private val TORONTO = Zone("America/Toronto", -300, US_ON, US_OFF)
private val MEXICO_CITY = Zone("America/Mexico_City", -360)
private val SAO_PAULO = Zone("America/Sao_Paulo", -180)
private val SYDNEY = Zone("Australia/Sydney", 600, AU_ON, AU_OFF)
private val MELBOURNE = Zone("Australia/Melbourne", 600, AU_ON, AU_OFF)
private val ADELAIDE = Zone("Australia/Adelaide", 570, AU_ON, AU_OFF)
private val PERTH = Zone("Australia/Perth", 480)
private val BRISBANE = Zone("Australia/Brisbane", 600)
private val TOKYO = Zone("Asia/Tokyo", 540)
private val SEOUL = Zone("Asia/Seoul", 540)
private val SHANGHAI = Zone("Asia/Shanghai", 480)
private val HONG_KONG = Zone("Asia/Hong_Kong", 480)
private val TAIPEI = Zone("Asia/Taipei", 480)

/** Every bundled zone, for the place form's time-zone choices. */
val ZONES: List<Zone> =
    listOf(
        KARACHI,
        KOLKATA,
        DHAKA,
        KABUL,
        JAKARTA,
        SINGAPORE,
        KUALA_LUMPUR,
        MANILA,
        BANGKOK,
        HO_CHI_MINH,
        COLOMBO,
        KATHMANDU,
        YANGON,
        ISTANBUL,
        DUBAI,
        RIYADH,
        DOHA,
        MUSCAT,
        BAHRAIN,
        AMMAN,
        BAGHDAD,
        KUWAIT,
        CAIRO,
        TEHRAN,
        TASHKENT,
        BAKU,
        TBILISI,
        YEREVAN,
        NAIROBI,
        LAGOS,
        JOHANNESBURG,
        LONDON,
        PARIS,
        BERLIN,
        MADRID,
        ROME,
        AMSTERDAM,
        LISBON,
        STOCKHOLM,
        WARSAW,
        ATHENS,
        HELSINKI,
        KYIV,
        BUCHAREST,
        MOSCOW,
        NEW_YORK,
        DETROIT,
        CHICAGO,
        DENVER,
        PHOENIX,
        LOS_ANGELES,
        TORONTO,
        MEXICO_CITY,
        SAO_PAULO,
        SYDNEY,
        MELBOURNE,
        ADELAIDE,
        PERTH,
        BRISBANE,
        TOKYO,
        SEOUL,
        SHANGHAI,
        HONG_KONG,
        TAIPEI,
    )

fun zoneById(id: String): Zone? = ZONES.firstOrNull { it.id == id }

/**
 * shortcut: a hand-picked list, limited to zones the rules above represent exactly and countries with a fully computed method;
 * replace with a generated city database. Small South Asian towns are included so a search finds a nearby place offline.
 */
val CITIES =
    listOf(
        City("pk-karachi", "Karachi", "PK", 24.8607, 67.0011, KARACHI),
        City("pk-lahore", "Lahore", "PK", 31.5204, 74.3587, KARACHI),
        City("pk-islamabad", "Islamabad", "PK", 33.6844, 73.0479, KARACHI),
        City("pk-rawalpindi", "Rawalpindi", "PK", 33.5651, 73.0169, KARACHI),
        City("pk-faisalabad", "Faisalabad", "PK", 31.4504, 73.1350, KARACHI),
        City("pk-multan", "Multan", "PK", 30.1575, 71.5249, KARACHI),
        City("pk-peshawar", "Peshawar", "PK", 34.0151, 71.5249, KARACHI),
        City("pk-quetta", "Quetta", "PK", 30.1798, 66.9750, KARACHI),
        City("pk-hyderabad", "Hyderabad", "PK", 25.3960, 68.3578, KARACHI),
        City("pk-gujranwala", "Gujranwala", "PK", 32.1877, 74.1945, KARACHI),
        City("pk-sialkot", "Sialkot", "PK", 32.4945, 74.5229, KARACHI),
        City("pk-sargodha", "Sargodha", "PK", 32.0836, 72.6711, KARACHI),
        City("pk-bahawalpur", "Bahawalpur", "PK", 29.3956, 71.6836, KARACHI),
        City("pk-sukkur", "Sukkur", "PK", 27.7052, 68.8574, KARACHI),
        City("pk-abbottabad", "Abbottabad", "PK", 34.1688, 73.2215, KARACHI),
        City("pk-muzaffarabad", "Muzaffarabad", "PK", 34.3700, 73.4711, KARACHI),
        City("pk-gilgit", "Gilgit", "PK", 35.9208, 74.3144, KARACHI),
        City("pk-gujrat", "Gujrat", "PK", 32.5736, 74.0789, KARACHI),
        City("pk-sahiwal", "Sahiwal", "PK", 30.6682, 73.1114, KARACHI),
        City("pk-jhang", "Jhang", "PK", 31.2681, 72.3181, KARACHI),
        City("pk-sheikhupura", "Sheikhupura", "PK", 31.7131, 73.9783, KARACHI),
        City("pk-mardan", "Mardan", "PK", 34.1986, 72.0404, KARACHI),
        City("pk-kasur", "Kasur", "PK", 31.1187, 74.4503, KARACHI),
        City("pk-okara", "Okara", "PK", 30.8138, 73.4534, KARACHI),
        City("pk-dg-khan", "Dera Ghazi Khan", "PK", 30.0459, 70.6403, KARACHI),
        City("pk-mirpur", "Mirpur", "PK", 33.1484, 73.7517, KARACHI),
        City("pk-skardu", "Skardu", "PK", 35.2971, 75.6333, KARACHI),
        City("pk-chitral", "Chitral", "PK", 35.8510, 71.7865, KARACHI),
        City("pk-turbat", "Turbat", "PK", 26.0031, 63.0544, KARACHI),
        City("pk-khuzdar", "Khuzdar", "PK", 27.8119, 66.6109, KARACHI),
        City("pk-nawabshah", "Nawabshah", "PK", 26.2442, 68.4100, KARACHI),
        City("pk-larkana", "Larkana", "PK", 27.5590, 68.2264, KARACHI),
        City("pk-jacobabad", "Jacobabad", "PK", 28.2810, 68.4376, KARACHI),
        City("pk-rahim-yar-khan", "Rahim Yar Khan", "PK", 28.4202, 70.2952, KARACHI),
        City("pk-attock", "Attock", "PK", 33.7660, 72.3609, KARACHI),
        City("pk-jhelum", "Jhelum", "PK", 32.9425, 73.7257, KARACHI),
        City("pk-chakwal", "Chakwal", "PK", 32.9329, 72.8630, KARACHI),
        City("pk-vehari", "Vehari", "PK", 30.0442, 72.3441, KARACHI),
        City("pk-khanewal", "Khanewal", "PK", 30.3017, 71.9321, KARACHI),
        City("pk-hafizabad", "Hafizabad", "PK", 32.0709, 73.6880, KARACHI),
        City("pk-narowal", "Narowal", "PK", 32.1019, 74.8730, KARACHI),
        City("pk-mandi-bahauddin", "Mandi Bahauddin", "PK", 32.5861, 73.4912, KARACHI),
        City("pk-bhimber", "Bhimber", "PK", 32.9757, 74.0795, KARACHI),
        City("pk-gwadar", "Gwadar", "PK", 25.1264, 62.3225, KARACHI),
        City("in-delhi", "Delhi", "IN", 28.6139, 77.2090, KOLKATA),
        City("in-mumbai", "Mumbai", "IN", 19.0760, 72.8777, KOLKATA),
        City("in-hyderabad", "Hyderabad", "IN", 17.3850, 78.4867, KOLKATA),
        City("in-bengaluru", "Bengaluru", "IN", 12.9716, 77.5946, KOLKATA),
        City("in-kolkata", "Kolkata", "IN", 22.5726, 88.3639, KOLKATA),
        City("in-lucknow", "Lucknow", "IN", 26.8467, 80.9462, KOLKATA),
        City("in-chennai", "Chennai", "IN", 13.0827, 80.2707, KOLKATA),
        City("in-srinagar", "Srinagar", "IN", 34.0837, 74.7973, KOLKATA),
        City("in-ahmedabad", "Ahmedabad", "IN", 23.0225, 72.5714, KOLKATA),
        City("in-pune", "Pune", "IN", 18.5204, 73.8567, KOLKATA),
        City("in-jaipur", "Jaipur", "IN", 26.9124, 75.7873, KOLKATA),
        City("in-bhopal", "Bhopal", "IN", 23.2599, 77.4126, KOLKATA),
        City("in-patna", "Patna", "IN", 25.5941, 85.1376, KOLKATA),
        City("in-coimbatore", "Coimbatore", "IN", 11.0168, 76.9558, KOLKATA),
        City("in-kanpur", "Kanpur", "IN", 26.4499, 80.3319, KOLKATA),
        City("in-nagpur", "Nagpur", "IN", 21.1458, 79.0882, KOLKATA),
        City("in-guwahati", "Guwahati", "IN", 26.1445, 91.7362, KOLKATA),
        City("bd-dhaka", "Dhaka", "BD", 23.8103, 90.4125, DHAKA),
        City("bd-chittagong", "Chittagong", "BD", 22.3569, 91.7832, DHAKA),
        City("bd-sylhet", "Sylhet", "BD", 24.8949, 91.8687, DHAKA),
        City("bd-rajshahi", "Rajshahi", "BD", 24.3636, 88.6241, DHAKA),
        City("bd-khulna", "Khulna", "BD", 22.8456, 89.5403, DHAKA),
        City("bd-mymensingh", "Mymensingh", "BD", 24.7471, 90.4203, DHAKA),
        City("af-kabul", "Kabul", "AF", 34.5553, 69.2075, KABUL),
        City("af-kandahar", "Kandahar", "AF", 31.6100, 65.7100, KABUL),
        City("af-herat", "Herat", "AF", 34.3529, 62.2040, KABUL),
        City("id-jakarta", "Jakarta", "ID", -6.2088, 106.8456, JAKARTA),
        City("id-bandung", "Bandung", "ID", -6.9175, 107.6191, JAKARTA),
        City("id-surabaya", "Surabaya", "ID", -7.2575, 112.7521, JAKARTA),
        City("id-medan", "Medan", "ID", 3.5952, 98.6722, JAKARTA),
        City("id-makassar", "Makassar", "ID", -5.1477, 119.4327, JAKARTA),
        City("sg-singapore", "Singapore", "SG", 1.3521, 103.8198, SINGAPORE),
        City("my-kuala-lumpur", "Kuala Lumpur", "MY", 3.1390, 101.6869, KUALA_LUMPUR),
        City("my-george-town", "George Town", "MY", 5.4141, 100.3288, KUALA_LUMPUR),
        City("my-ipoh", "Ipoh", "MY", 4.5975, 101.0901, KUALA_LUMPUR),
        City("my-johor-bahru", "Johor Bahru", "MY", 1.4927, 103.7414, KUALA_LUMPUR),
        City("my-kota-bharu", "Kota Bharu", "MY", 6.1256, 102.2386, KUALA_LUMPUR),
        City("ph-manila", "Manila", "PH", 14.5995, 120.9842, MANILA),
        City("ph-cebu", "Cebu City", "PH", 10.3157, 123.8854, MANILA),
        City("ph-davao", "Davao City", "PH", 7.1907, 125.4553, MANILA),
        City("th-bangkok", "Bangkok", "TH", 13.7563, 100.5018, BANGKOK),
        City("th-hat-yai", "Hat Yai", "TH", 7.0084, 100.4767, BANGKOK),
        City("vn-hanoi", "Hanoi", "VN", 21.0278, 105.8342, HO_CHI_MINH),
        City("vn-ho-chi-minh", "Ho Chi Minh City", "VN", 10.8231, 106.6297, HO_CHI_MINH),
        City("lk-colombo", "Colombo", "LK", 6.9271, 79.8612, COLOMBO),
        City("lk-kandy", "Kandy", "LK", 7.2906, 80.6337, COLOMBO),
        City("np-kathmandu", "Kathmandu", "NP", 27.7172, 85.3240, KATHMANDU),
        City("mm-yangon", "Yangon", "MM", 16.8409, 96.1735, YANGON),
        City("tr-istanbul", "Istanbul", "TR", 41.0082, 28.9784, ISTANBUL),
        City("tr-ankara", "Ankara", "TR", 39.9334, 32.8597, ISTANBUL),
        City("tr-izmir", "İzmir", "TR", 38.4237, 27.1428, ISTANBUL),
        City("ae-dubai", "Dubai", "AE", 25.2048, 55.2708, DUBAI),
        City("ae-abu-dhabi", "Abu Dhabi", "AE", 24.4539, 54.3773, DUBAI),
        City("ae-sharjah", "Sharjah", "AE", 25.3463, 55.4209, DUBAI),
        City("sa-riyadh", "Riyadh", "SA", 24.7136, 46.6753, RIYADH),
        City("sa-jeddah", "Jeddah", "SA", 21.4858, 39.1925, RIYADH),
        City("sa-makkah", "Makkah", "SA", 21.3891, 39.8579, RIYADH),
        City("sa-madinah", "Madinah", "SA", 24.4672, 39.6111, RIYADH),
        City("sa-dammam", "Dammam", "SA", 26.4207, 50.0888, RIYADH),
        City("qa-doha", "Doha", "QA", 25.2854, 51.5310, DOHA),
        City("om-muscat", "Muscat", "OM", 23.5880, 58.3829, MUSCAT),
        City("bh-manama", "Manama", "BH", 26.2285, 50.5860, BAHRAIN),
        City("jo-amman", "Amman", "JO", 31.9539, 35.9106, AMMAN),
        City("iq-baghdad", "Baghdad", "IQ", 33.3152, 44.3661, BAGHDAD),
        City("iq-basra", "Basra", "IQ", 30.5081, 47.7835, BAGHDAD),
        City("kw-kuwait-city", "Kuwait City", "KW", 29.3759, 47.9774, KUWAIT),
        City("eg-cairo", "Cairo", "EG", 30.0444, 31.2357, CAIRO),
        City("eg-alexandria", "Alexandria", "EG", 31.2001, 29.9187, CAIRO),
        City("ir-tehran", "Tehran", "IR", 35.6892, 51.3890, TEHRAN),
        City("ir-mashhad", "Mashhad", "IR", 36.2605, 59.6168, TEHRAN),
        City("ir-isfahan", "Isfahan", "IR", 32.6546, 51.6680, TEHRAN),
        City("uz-tashkent", "Tashkent", "UZ", 41.2995, 69.2401, TASHKENT),
        City("uz-samarkand", "Samarkand", "UZ", 39.6270, 66.9750, TASHKENT),
        City("az-baku", "Baku", "AZ", 40.4093, 49.8671, BAKU),
        City("ge-tbilisi", "Tbilisi", "GE", 41.7151, 44.8271, TBILISI),
        City("am-yerevan", "Yerevan", "AM", 40.1792, 44.4991, YEREVAN),
        City("ke-nairobi", "Nairobi", "KE", -1.2921, 36.8219, NAIROBI),
        City("ke-mombasa", "Mombasa", "KE", -4.0435, 39.6682, NAIROBI),
        City("ng-lagos", "Lagos", "NG", 6.5244, 3.3792, LAGOS),
        City("ng-abuja", "Abuja", "NG", 9.0765, 7.3986, LAGOS),
        City("ng-kano", "Kano", "NG", 12.0022, 8.5920, LAGOS),
        City("za-johannesburg", "Johannesburg", "ZA", -26.2041, 28.0473, JOHANNESBURG),
        City("za-cape-town", "Cape Town", "ZA", -33.9249, 18.4241, JOHANNESBURG),
        City("za-durban", "Durban", "ZA", -29.8587, 31.0218, JOHANNESBURG),
        City("gb-london", "London", "GB", 51.5074, -0.1278, LONDON),
        City("gb-birmingham", "Birmingham", "GB", 52.4862, -1.8904, LONDON),
        City("gb-manchester", "Manchester", "GB", 53.4808, -2.2426, LONDON),
        City("gb-leeds", "Leeds", "GB", 53.8008, -1.5491, LONDON),
        City("gb-glasgow", "Glasgow", "GB", 55.8642, -4.2518, LONDON),
        City("fr-paris", "Paris", "FR", 48.8566, 2.3522, PARIS),
        City("fr-marseille", "Marseille", "FR", 43.2965, 5.3698, PARIS),
        City("fr-lyon", "Lyon", "FR", 45.7640, 4.8357, PARIS),
        City("de-berlin", "Berlin", "DE", 52.5200, 13.4050, BERLIN),
        City("de-hamburg", "Hamburg", "DE", 53.5511, 9.9937, BERLIN),
        City("de-munich", "Munich", "DE", 48.1351, 11.5820, BERLIN),
        City("de-frankfurt", "Frankfurt", "DE", 50.1109, 8.6821, BERLIN),
        City("es-madrid", "Madrid", "ES", 40.4168, -3.7038, MADRID),
        City("es-barcelona", "Barcelona", "ES", 41.3874, 2.1686, MADRID),
        City("it-rome", "Rome", "IT", 41.9028, 12.4964, ROME),
        City("it-milan", "Milan", "IT", 45.4642, 9.1900, ROME),
        City("nl-amsterdam", "Amsterdam", "NL", 52.3676, 4.9041, AMSTERDAM),
        City("pt-lisbon", "Lisbon", "PT", 38.7223, -9.1393, LISBON),
        City("se-stockholm", "Stockholm", "SE", 59.3293, 18.0686, STOCKHOLM),
        City("pl-warsaw", "Warsaw", "PL", 52.2297, 21.0122, WARSAW),
        City("gr-athens", "Athens", "GR", 37.9838, 23.7275, ATHENS),
        City("fi-helsinki", "Helsinki", "FI", 60.1699, 24.9384, HELSINKI),
        City("ua-kyiv", "Kyiv", "UA", 50.4501, 30.5234, KYIV),
        City("ro-bucharest", "Bucharest", "RO", 44.4268, 26.1025, BUCHAREST),
        City("ru-moscow", "Moscow", "RU", 55.7558, 37.6173, MOSCOW),
        City("ru-kazan", "Kazan", "RU", 55.8304, 49.0661, MOSCOW),
        City("us-new-york", "New York", "US", 40.7128, -74.0060, NEW_YORK),
        City("us-chicago", "Chicago", "US", 41.8781, -87.6298, CHICAGO),
        City("us-houston", "Houston", "US", 29.7604, -95.3698, CHICAGO),
        City("us-los-angeles", "Los Angeles", "US", 34.0522, -118.2437, LOS_ANGELES),
        City("us-detroit", "Detroit", "US", 42.3314, -83.0458, DETROIT),
        City("us-denver", "Denver", "US", 39.7392, -104.9903, DENVER),
        City("us-phoenix", "Phoenix", "US", 33.4484, -112.0740, PHOENIX),
        City("ca-toronto", "Toronto", "CA", 43.6532, -79.3832, TORONTO),
        City("ca-montreal", "Montreal", "CA", 45.5019, -73.5674, TORONTO),
        City("mx-mexico-city", "Mexico City", "MX", 19.4326, -99.1332, MEXICO_CITY),
        City("br-sao-paulo", "São Paulo", "BR", -23.5505, -46.6333, SAO_PAULO),
        City("au-sydney", "Sydney", "AU", -33.8688, 151.2093, SYDNEY),
        City("au-melbourne", "Melbourne", "AU", -37.8136, 144.9631, MELBOURNE),
        City("au-adelaide", "Adelaide", "AU", -34.9285, 138.6007, ADELAIDE),
        City("au-perth", "Perth", "AU", -31.9505, 115.8605, PERTH),
        City("au-brisbane", "Brisbane", "AU", -27.4698, 153.0251, BRISBANE),
        City("jp-tokyo", "Tokyo", "JP", 35.6762, 139.6503, TOKYO),
        City("kr-seoul", "Seoul", "KR", 37.5665, 126.9780, SEOUL),
        City("cn-beijing", "Beijing", "CN", 39.9042, 116.4074, SHANGHAI),
        City("cn-shanghai", "Shanghai", "CN", 31.2304, 121.4737, SHANGHAI),
        City("hk-hong-kong", "Hong Kong", "HK", 22.3193, 114.1694, HONG_KONG),
        City("tw-taipei", "Taipei", "TW", 25.0330, 121.5654, TAIPEI),
    )

fun cityById(id: String): City? = CITIES.firstOrNull { it.id == id }
