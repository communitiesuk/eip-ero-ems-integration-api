package uk.gov.dluhc.emsintegrationapi.testsupport.testdata

import org.apache.commons.lang3.RandomStringUtils
import org.apache.commons.lang3.RandomUtils
import uk.gov.dluhc.emsintegrationapi.testsupport.testdata.DataFaker.Companion.faker
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit.SECONDS
import java.util.concurrent.TimeUnit
import kotlin.random.Random

const val MIN_AGE = 18
const val MAX_AGE = 99
const val MIN_LENGTH = 5

fun getIerDsApplicationId(): String = randomHexadecimalString(24)

fun getRandomIpAddress(): String =
    with(faker.internet()) {
        if (Random.nextBoolean()) ipV4Address() else ipV6Address()
    }

fun getPastDateTime(days: Int = MIN_LENGTH): Instant =
    faker
        .timeAndDate()
        .past(days.toLong(), TimeUnit.DAYS)
        .truncatedTo(SECONDS)

fun getRandomGssCode() = "E${RandomStringUtils.secure().nextNumeric(8)}"

fun getRandomEroId(): String = "${faker.address().city().lowercase()}-city-council"

fun getRandomEmailAddress(): String = "contact@${getRandomEroId().replaceSpacesWith("-")}.gov.uk"

fun getRandomDOB(): LocalDate =
    faker
        .timeAndDate()
        .birthday(MIN_AGE, MAX_AGE)

fun getRandomString(length: Int = MIN_LENGTH): String = RandomStringUtils.secure().nextAlphabetic(length)

fun getRandomAlphaNumeric(maxLength: Int = MIN_LENGTH): String = RandomStringUtils.secure().nextAlphanumeric(maxLength)

fun getRandomPastDate(inDays: Int = MIN_LENGTH): LocalDate =
    faker
        .timeAndDate()
        .past(inDays.toLong(), TimeUnit.DAYS)
        .atZone(ZoneOffset.UTC)
        .toLocalDate()

fun randomHexadecimalString(size: Int): String {
    var generated = ""
    while (generated.length <= size) {
        generated += Integer.toHexString(RandomUtils.secure().randomInt())
    }
    return generated.substring(0, size)
}

fun getRandomEroName() = "${faker.address().city()} City Council"

fun getRandomLocalAuthorityName() = "${faker.address().city()} City Council"

fun getRandomPhoneNumber(): String = faker.phoneNumber().cellPhone()

fun getRandomWebsiteAddress(): String = "https://www.${getRandomEroId().replaceSpacesWith("-")}.gov.uk"

fun getRandomApplicationReference(): String = "P" + getRandomAlphaNumeric(9)
