/*
 * Copyright 2022-2026 benelog GmbH & Co. KG
 *
 *     Licensed under the Apache License, Version 2.0 (the "License");
 *     you may not use this file except in compliance with the License.
 *     You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *     Unless required by applicable law or agreed to in writing, software
 *     distributed under the License is distributed on an "AS IS" BASIS,
 *     WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *     See the License for the specific language governing permissions and
 *     limitations under the License.
 */
package io.openepcis.eventhash.constant;

import io.openepcis.constants.EPCIS;
import org.apache.commons.collections4.MultiValuedMap;
import org.apache.commons.collections4.multimap.ArrayListValuedHashMap;

import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static java.util.Map.entry;

/**
 * Shared constants used by the XML/JSON parsers and the {@link io.openepcis.eventhash.ContextNode} canonicalization step.
 * Includes EPCIS field lists, URN prefixes, and the immutable exclusion list.
 */
public class ConstantEventHashInfo {

    private ConstantEventHashInfo() {
    }

    // Constant information required for reading, sorting, modification and conversion of the JSON/XML
    // EPCIS event field information.
    public static final List<String> EPC_LISTS = List.of(EPCIS.EPC_LIST, EPCIS.CHILD_EPCS, EPCIS.INPUT_EPC_LIST, EPCIS.OUTPUT_EPC_LIST);
    public static final List<String> TIME_ATTRIBUTE_LIST = List.of(EPCIS.EVENT_TIME, EPCIS.TIME, EPCIS.START_TIME, EPCIS.END_TIME);
    public static final String DIGIT_CHECKER = "^-?\\d+(\\.\\d+)?$";
    // Exponent number like 2.12E-4, at most 3 exponent digits so 1E999999999 stays text
    public static final String EXPONENT_NUMBER_CHECKER = "^-?\\d+(\\.\\d+)?[eE][-+]?\\d{1,3}$";
    public static final List<String> DUPLICATE_ENTRY_CHECK = List.of(EPCIS.SET, EPCIS.UNSET);
    public static final Map<String, String> LIST_OF_OBJECTS = Map.ofEntries(
            entry(EPCIS.QUANTITY_LIST, EPCIS.QUANTITY_ELEMENT),
            entry(EPCIS.CHILD_QUANTITY_LIST, EPCIS.QUANTITY_ELEMENT),
            entry(EPCIS.INPUT_QUANTITY_LIST, EPCIS.QUANTITY_ELEMENT),
            entry(EPCIS.OUTPUT_QUANTITY_LIST, EPCIS.QUANTITY_ELEMENT),
            entry(EPCIS.SENSOR_ELEMENT_LIST, EPCIS.SENSOR_ELEMENT),
            entry(EPCIS.SENSOR_REPORT, EPCIS.SENSOR_REPORT));
    public static final List<String> CLASS_IDENTIFIER_URN_PREFIX = List.of(EPCIS.CLASS_IDENTIFIER_URN_PREFIX_WITH_CLASS, EPCIS.CLASS_IDENTIFIER_URN_PREFIX_WITH_IDPAT);
    public static final List<String> SOURCE_DESTINATION_URN_PREFIX = List.of(EPCIS.PARTY_GLN_IDENTIFIER_URN_PREFIX, EPCIS.SERIALIZED_GLN_IDENTIFIER_URN_PREFIX);
    public static final List<String> GS1_ATTRIBUTES_PREFIX =
            List.of(
                    EPCIS.BIZ_STEP_URN_PREFIX,
                    EPCIS.DISPOSITION_URN_PREFIX,
                    EPCIS.BIZ_TRANSACTION_URN_PREFIX,
                    EPCIS.SRC_DEST_URN_PREFIX,
                    EPCIS.ERROR_REASON_URN_PREFIX);
    /**
     * Fields always omitted from the pre-hash string (recordTime, eventID, errorDeclaration, @context, etc.).
     * Immutable; callers that need extra fields excluded for a single hash run pass them to
     * {@link #effectiveFieldsToExcludeInPreHash(Collection)} rather than mutating this list.
     */
    public static final List<String> DEFAULT_FIELDS_TO_EXCLUDE_IN_PREHASH =
            List.of(
                    EPCIS.ERROR_DECLARATION,
                    EPCIS.DECLARATION_TIME,
                    EPCIS.REASON,
                    EPCIS.CORRECTIVE_EVENT_IDS,
                    EPCIS.CORRECTIVE_EVENT_ID,
                    EPCIS.RECORD_TIME,
                    EPCIS.EVENT_ID,
                    EPCIS.CERTIFICATION_INFO,
                    EPCIS.CONTEXT,
                    "rdfs:comment",
                    "#text",
                    "comment");

    /**
     * Build the effective set of fields to exclude from the pre-hash string for a single hash run:
     * the always-on {@link #DEFAULT_FIELDS_TO_EXCLUDE_IN_PREHASH} plus any caller-supplied fields.
     * When no extra fields are supplied the shared default list is returned unchanged (no allocation,
     * identical behaviour to before per-run exclusion existed).
     *
     * @param additionalFields extra field names to omit, or {@code null}/empty for defaults only
     * @return an immutable list combining the defaults with the additional fields
     */
    public static List<String> effectiveFieldsToExcludeInPreHash(final Collection<String> additionalFields) {
        if (additionalFields == null || additionalFields.isEmpty()) {
            return DEFAULT_FIELDS_TO_EXCLUDE_IN_PREHASH;
        }
        final List<String> effective = new ArrayList<>(DEFAULT_FIELDS_TO_EXCLUDE_IN_PREHASH);
        effective.addAll(additionalFields);
        return List.copyOf(effective);
    }

    public static final DateTimeFormatter DATE_FORMATTER = new DateTimeFormatterBuilder().appendInstant(3).toFormatter();

    // Variables to read XML and store the relevant information within the Context Node.
    public static final List<String> EPCIS_EVENT_TYPES =
            List.of(
                    EPCIS.OBJECT_EVENT,
                    EPCIS.AGGREGATION_EVENT,
                    EPCIS.TRANSACTION_EVENT,
                    EPCIS.TRANSFORMATION_EVENT,
                    EPCIS.ASSOCIATION_EVENT);
    public static final List<String> EXCLUDE_XML_FIELDS =
            List.of(
                    EPCIS.EPCIS_DOCUMENT_WITH_NAMESPACE,
                    EPCIS.EPCIS_BODY_IN_CAMEL_CASE,
                    EPCIS.EVENT_LIST_IN_CAMEL_CASE);
    public static final List<String> WHAT_DIMENSION_XML_PATH =
            List.of(
                    EPCIS.EPC + EPCIS.PATH_DELIMITER + EPCIS.EPC_LIST + EPCIS.PATH_DELIMITER,
                    EPCIS.EPC + EPCIS.PATH_DELIMITER + EPCIS.CHILD_EPCS + EPCIS.PATH_DELIMITER,
                    EPCIS.EPC + EPCIS.PATH_DELIMITER + EPCIS.INPUT_EPC_LIST + EPCIS.PATH_DELIMITER,
                    EPCIS.EPC + EPCIS.PATH_DELIMITER + EPCIS.OUTPUT_EPC_LIST + EPCIS.PATH_DELIMITER);
    public static final List<String> WHY_DIMENSION_XML_PATH =
            List.of(
                    EPCIS.BIZ_TRANSACTION + EPCIS.PATH_DELIMITER + EPCIS.BIZ_TRANSACTION_LIST,
                    EPCIS.SOURCE + EPCIS.PATH_DELIMITER + EPCIS.SOURCE_LIST,
                    EPCIS.DESTINATION + EPCIS.PATH_DELIMITER + EPCIS.DESTINATION_LIST);
    public static final List<String> HOW_DIMENSION_XML_PATH =
            List.of(
                    EPCIS.SENSOR_METADATA
                            + EPCIS.PATH_DELIMITER
                            + EPCIS.SENSOR_ELEMENT
                            + EPCIS.PATH_DELIMITER
                            + EPCIS.SENSOR_ELEMENT_LIST,
                    EPCIS.SENSOR_REPORT
                            + EPCIS.PATH_DELIMITER
                            + EPCIS.SENSOR_ELEMENT
                            + EPCIS.PATH_DELIMITER
                            + EPCIS.SENSOR_ELEMENT_LIST);
    /** Wrappers the event hash leaves out of XML: their children belong to their parent. */
    public static final List<String> XML_EXTENSION_WRAPPERS = List.of(EPCIS.EXTENSION, EPCIS.BASE_EXTENSION);
    /**
     * EPC pure identity URIs (TDS section 6.3, allowed by CBV 2.0 section 8.1.1) of schemes without a GS1
     * Digital Link: they enter the event hash as captured, as in the GS1 reference implementation.
     */
    public static final List<String> EPC_URN_WITHOUT_DIGITAL_LINK = List.of(
            "urn:epc:id:gid:", "urn:epc:id:usdod:", "urn:epc:id:adi:", "urn:epc:id:bic:", "urn:epc:id:imovn:");
    /** Start of the EPCIS XML schema namespaces, urn:epcglobal:epcis:xsd:1 and :2. */
    public static final String EPCIS_XML_NAMESPACE_PREFIX = "urn:epcglobal:epcis:";
    public static final List<String> USER_EXTENSION_WRAPPER =
            List.of(EPCIS.SENSOR_ELEMENT_LIST, EPCIS.SENSOR_ELEMENT);

    public static final List<String> EXCLUDE_LINE_BREAK =
            List.of(
                    EPCIS.EPC_LIST,
                    EPCIS.CHILD_EPCS,
                    EPCIS.INPUT_EPC_LIST,
                    EPCIS.OUTPUT_EPC_LIST,
                    EPCIS.OUTPUT_QUANTITY_LIST,
                    EPCIS.CHILD_QUANTITY_LIST,
                    EPCIS.INPUT_QUANTITY_LIST,
                    EPCIS.OUTPUT_QUANTITY_LIST,
                    EPCIS.QUANTITY_ELEMENT,
                    EPCIS.READ_POINT,
                    EPCIS.BIZ_LOCATION,
                    EPCIS.BIZ_TRANSACTION_LIST,
                    EPCIS.SOURCE_LIST,
                    EPCIS.DESTINATION_LIST,
                    EPCIS.SENSOR_ELEMENT_LIST,
                    EPCIS.SENSOR_ELEMENT,
                    EPCIS.SENSOR_METADATA,
                    EPCIS.SENSOR_REPORT,
                    EPCIS.TYPE,
                    EPCIS.PERSISTENT_DISPOSITION,
                    EPCIS.BIZ_TRANSACTION,
                    EPCIS.ILMD);

    /** Fields the EPCIS context types as IRIs ("@id"/"@vocab"); CBV 2.1 rule 15 expands a CURIE in them, text values stay as written. */
    public static final List<String> CURIE_IRI_FIELDS = List.of(
            EPCIS.BIZ_STEP, EPCIS.DISPOSITION, EPCIS.SET, EPCIS.UNSET, EPCIS.TYPE, EPCIS.EXCEPTION, EPCIS.COMPONENT,
            EPCIS.ID, EPCIS.EPC, EPCIS.EPC_LIST, EPCIS.CHILD_EPCS, EPCIS.INPUT_EPC_LIST, EPCIS.OUTPUT_EPC_LIST,
            EPCIS.EPC_CLASS, EPCIS.PARENT_ID, EPCIS.TRANSFORMATION_ID, EPCIS.BIZ_TRANSACTION, EPCIS.SOURCE, EPCIS.DESTINATION,
            EPCIS.DEVICE_ID, EPCIS.DEVICE_META_DATA, EPCIS.RAW_DATA, EPCIS.DATA_PROCESSING_METHOD, EPCIS.BIZ_RULES,
            EPCIS.MICROORGANISM, EPCIS.CHEMICAL_SUBSTANCE, EPCIS.COORDINATE_REFERENCE_SYSTEM, EPCIS.URI_VALUE);
    /** CURIE prefixes CBV 2.1 rule 15 fixes, whatever a document declares. */
    public static final Map<String, String> RULE_15_PREFIXES = Map.of(
            EPCIS.GS1, EPCIS.GS1_VOC_DOMAIN, EPCIS.CBV, EPCIS.GS1_CBV_DOMAIN, EPCIS.EPCIS_NAMESPACE_PREFIX, EPCIS.GS1_EPCIS_DOMAIN);

    public static final List<String> SHORTNAME_FIELDS =
            List.of(
                    EPCIS.EPC,
                    EPCIS.EPC_CLASS,
                    EPCIS.ID,
                    EPCIS.DEVICE_ID,
                    EPCIS.DEVICE_META_DATA,
                    EPCIS.RAW_DATA,
                    EPCIS.DATA_PROCESSING_METHOD,
                    EPCIS.BIZ_RULES,
                    EPCIS.MICROORGANISM,
                    EPCIS.CHEMICAL_SUBSTANCE,
                    EPCIS.COORDINATE_REFERENCE_SYSTEM,
                    EPCIS.URI_VALUE);
    public static final Map<String, String> SENSOR_REPORT_FORMAT = new HashMap<>();
    public static final MultiValuedMap<String, String> BARE_STRING_FIELD_PARENT_CHILD = new ArrayListValuedHashMap<>();

    static {
        BARE_STRING_FIELD_PARENT_CHILD.put(EPCIS.BIZ_STEP, EPCIS.BIZ_STEP);
        BARE_STRING_FIELD_PARENT_CHILD.put(EPCIS.DISPOSITION, EPCIS.DISPOSITION);
        BARE_STRING_FIELD_PARENT_CHILD.put(EPCIS.BIZ_TRANSACTION_LIST, EPCIS.TYPE);
        BARE_STRING_FIELD_PARENT_CHILD.put(EPCIS.PERSISTENT_DISPOSITION, EPCIS.SET);
        BARE_STRING_FIELD_PARENT_CHILD.put(EPCIS.PERSISTENT_DISPOSITION, EPCIS.UNSET);
        BARE_STRING_FIELD_PARENT_CHILD.put(EPCIS.SOURCE_LIST, EPCIS.TYPE);
        BARE_STRING_FIELD_PARENT_CHILD.put(EPCIS.DESTINATION_LIST, EPCIS.TYPE);

        SENSOR_REPORT_FORMAT.put(EPCIS.TYPE, EPCIS.GS1_VOC_DOMAIN);
        SENSOR_REPORT_FORMAT.put(EPCIS.EXCEPTION, EPCIS.GS1_VOC_DOMAIN);
        SENSOR_REPORT_FORMAT.put(EPCIS.COMPONENT, EPCIS.GS1_CBV_DOMAIN + "Comp-");
    }
}
