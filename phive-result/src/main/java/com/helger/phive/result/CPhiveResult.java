/*
 * Copyright (C) 2014-2026 Philip Helger (www.helger.com)
 * philip[at]helger[dot]com
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *         http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.helger.phive.result;

import com.helger.annotation.concurrent.Immutable;

/**
 * Constants for the JSON and XML representation of validation results. Both formats use the same
 * names; only the elements of the lists differ in XML ({@link #XML_RESULT} and {@link #XML_ITEM}).
 *
 * @author Philip Helger
 * @since 13.0.0 (replaces <code>CPhiveJson</code> and <code>CPhiveXML</code>)
 */
@Immutable
public final class CPhiveResult
{
  /**
   * The version of the result format before v13.0.0. It is not contained in the result itself - a
   * result without format version is considered to be in this version.
   *
   * @since 13.0.2
   */
  public static final String FORMAT_VERSION_V1 = "1.0";

  /** The version of the result format since v13.0.0 */
  public static final String FORMAT_VERSION_V2 = "2.0";

  /** The version of the result format, contained in every result */
  public static final String FORMAT_VERSION = FORMAT_VERSION_V2;

  /** The XML namespace URI of all elements of the XML representation */
  public static final String XML_NAMESPACE_URI = "urn:com:helger:phive:result:v2.0";

  /** The default name of the XML root element */
  public static final String XML_ROOT_ELEMENT = "validationResult";

  /** The path of the XML Schema of the XML representation within the class path */
  public static final String XSD_PATH = "schemas/phive-result-2.0.xsd";

  /** The path of the JSON Schema of the JSON representation within the class path */
  public static final String JSON_SCHEMA_PATH = "schemas/phive-result-2.0.schema.json";

  // Root
  public static final String FORMAT_VERSION_NAME = "formatVersion";
  public static final String VALIDATION_DATETIME = "validationDateTime";
  public static final String VALIDATION_SOURCE = "validationSource";
  public static final String SOURCE_DOCUMENT = "sourceDocument";
  public static final String VES = "ves";
  public static final String VALIDITY = "validity";
  public static final String SUCCESS = "success";
  public static final String INTERRUPTED = "interrupted";
  public static final String MOST_SEVERE_ERROR_LEVEL = "mostSevereErrorLevel";
  public static final String RESULTS = "results";
  public static final String DURATION_MS = "durationMS";

  // Validation source
  public static final String SOURCE_TYPE_ID = "sourceTypeID";
  public static final String SYSTEM_ID = "systemID";
  public static final String PARTIAL_SOURCE = "partialSource";
  public static final String PAYLOAD_BASE64 = "payloadBase64";

  // Source document
  public static final String FILE_NAME = "fileName";
  public static final String MIME_TYPE = "mimeType";
  public static final String DESCRIPTION = "description";
  public static final String SIZE = "size";
  public static final String SHA256 = "sha256";

  // VES
  public static final String VESID = "vesid";
  public static final String NAME = "name";
  public static final String DEPRECATED = "deprecated";
  public static final String STATUS = "status";
  public static final String STATUS_LAST_MODIFICATION = "lastModification";
  public static final String STATUS_TYPE = "type";
  public static final String STATUS_VALID_FROM = "validFrom";
  public static final String STATUS_VALID_TO = "validTo";
  public static final String STATUS_DEPRECATION_REASON = "deprecationReason";
  public static final String STATUS_REPLACEMENT_VESID = "replacementVesid";

  // Result of a single validation layer
  public static final String ARTIFACT_TYPE = "artifactType";
  public static final String ARTIFACT_PATH_TYPE = "artifactPathType";
  public static final String ARTIFACT_PATH = "artifactPath";
  public static final String ITEMS = "items";

  // Item (error)
  public static final String ERROR_DATETIME = "errorDateTime";
  public static final String ERROR_LEVEL = "errorLevel";
  public static final String ERROR_ID = "errorID";
  public static final String ERROR_FIELD_NAME = "errorFieldName";
  public static final String ERROR_LOCATION = "errorLocation";
  public static final String TEST = "test";
  public static final String ERROR_TEXT = "errorText";
  public static final String EXCEPTION = "exception";

  // Error location
  public static final String RESOURCE_ID = "resource";
  public static final String LINE_NUM = "line";
  public static final String COLUMN_NUM = "col";

  // Exception
  public static final String EXCEPTION_CLASS = "class";
  public static final String EXCEPTION_MESSAGE = "message";
  public static final String EXCEPTION_STACK_TRACE = "stackTrace";

  // XML only - the list elements
  public static final String XML_RESULT = "result";
  public static final String XML_ITEM = "item";

  // Format version 1.0 only
  /**
   * The name of the structured error location in format version 1.0 - it is {@link #ERROR_LOCATION}
   * since format version 2.0.
   *
   * @since 13.0.2
   */
  public static final String V1_ERROR_LOCATION = "errorLocationObj";
  /**
   * The value of the tri-state <code>success</code> of a layer in format version 1.0 for a valid
   * layer.
   *
   * @since 13.0.2
   */
  public static final String V1_SUCCESS_TRUE = "TRUE";
  /**
   * The value of the tri-state <code>success</code> of a layer in format version 1.0 for an invalid
   * layer.
   *
   * @since 13.0.2
   */
  public static final String V1_SUCCESS_FALSE = "FALSE";
  /**
   * The value of the tri-state <code>success</code> of a layer in format version 1.0 for a skipped,
   * not applicable or unclear layer.
   *
   * @since 13.0.2
   */
  public static final String V1_SUCCESS_UNDEFINED = "UNDEFINED";

  // Values
  /** The artefact type of a global error */
  public static final String ARTIFACT_TYPE_INPUT_PARAMETER = "input-parameter";
  /** The artefact path of a global error */
  public static final String ARTIFACT_PATH_NONE = "none";

  public static final String ARTIFACT_PATH_TYPE_CLASSPATH = "classpath";
  public static final String ARTIFACT_PATH_TYPE_FILE = "file";
  public static final String ARTIFACT_PATH_TYPE_URL = "url";
  public static final String ARTIFACT_PATH_TYPE_IN_MEMORY = "in-memory";
  public static final String ARTIFACT_PATH_TYPE_WRAPPED = "wrapped";
  public static final String ARTIFACT_PATH_TYPE_UNKNOWN = "unknown";

  private CPhiveResult ()
  {}
}
