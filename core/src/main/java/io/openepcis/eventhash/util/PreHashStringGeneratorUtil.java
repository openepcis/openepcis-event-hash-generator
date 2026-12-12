package io.openepcis.eventhash.util;

import io.openepcis.constants.EPCIS;
import io.openepcis.eventhash.constant.ConstantEventHashInfo;
import io.openepcis.digitallink.utils.Gs1UriEscape;
import io.openepcis.identifiers.converter.util.ConverterUtil;
import org.apache.commons.lang3.StringUtils;

import java.time.Instant;

import static io.openepcis.eventhash.constant.ConstantEventHashInfo.DATE_FORMATTER;

public final class PreHashStringGeneratorUtil {

    private PreHashStringGeneratorUtil() {
    }


    /**
     * Timestamp at millisecond precision. Sub-millisecond digits are rounded half-up (CBV rule 9); values with 3 or fewer decimals are returned unchanged.
     */
    public static String formatCanonicalTime(final String value) {
        final Instant parsed = Instant.parse(value);
        final long millis = Math.round(parsed.getNano() / 1_000_000.0);
        return DATE_FORMATTER.format(Instant.ofEpochSecond(parsed.getEpochSecond()).plusMillis(millis));
    }

    /**
     * CBV rule 18-II: the constrained canonical Digital Link used in the pre-hash carries NO query string.
     */
    public static String stripQueryParameters(final String uri) {
        if (StringUtils.isBlank(uri) || !uri.startsWith(EPCIS.GS1_IDENTIFIER_DOMAIN)) return uri;
        final int q = uri.indexOf("?");
        return q < 0 ? uri : uri.substring(0, q);
    }

    /**
     * The values of a Digital Link as the GS1 reference implementation writes them in the
     * pre-hash: the characters EPC TDS escapes ({@code " % & / < > ?} and {@code #}) as triplets,
     * every other character raw. {@code /21/A%21B}, {@code /21/A!B} and
     * {@code urn:epc:id:sgtin:...A!B} therefore give the same pre-hash, the one the reference
     * gives for the URN.
     */
    static String referenceForm(final String uri) {
        return StringUtils.isBlank(uri) || !uri.startsWith(EPCIS.GS1_IDENTIFIER_DOMAIN) ? uri : Gs1UriEscape.toUrnForm(uri);
    }

    /**
     * URN instance identifier to constrained canonical Digital Link (query string stripped, CBV rule 18-II).
     */
    public static String toUri(final String v) {
        if (ConstantEventHashInfo.EPC_URN_WITHOUT_DIGITAL_LINK.stream().anyMatch(v::startsWith)) {
            return v;
        }
        return referenceForm(stripQueryParameters(ConverterUtil.toURI(v)));
    }

    /**
     * Web-URI or short-name Digital Link to constrained canonical form on id.gs1.org (query string stripped, CBV rule 18-II).
     */
    public static String shortName(final String v) {
        return referenceForm(stripQueryParameters(ConverterUtil.shortNameReplacer(v)));
    }

    /**
     * URN class-level identifier to constrained canonical Digital Link (query string stripped, CBV rule 18-II).
     */
    public static String toUriClass(final String v) {
        return referenceForm(stripQueryParameters(ConverterUtil.toURIForClassLevelIdentifier(v)));
    }
}

