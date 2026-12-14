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
package com.helger.phive.result.json;

import java.time.OffsetDateTime;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.datetime.web.PDTWebDateHelper;
import com.helger.json.IJson;
import com.helger.json.IJsonArray;
import com.helger.json.IJsonObject;
import com.helger.json.JsonArray;
import com.helger.json.JsonObject;
import com.helger.phive.api.validity.EExtendedValidity;
import com.helger.phive.result.CPhiveResult;
import com.helger.phive.result.PhiveResultHelper;
import com.helger.phive.result.model.PhiveResult;
import com.helger.phive.result.model.PhiveResultException;
import com.helger.phive.result.model.PhiveResultItem;
import com.helger.phive.result.model.PhiveResultLayer;
import com.helger.phive.result.model.PhiveResultLocation;
import com.helger.phive.result.model.PhiveResultSource;
import com.helger.phive.result.model.PhiveResultSourceDocument;
import com.helger.phive.result.model.PhiveResultVES;
import com.helger.phive.result.model.PhiveResultVESStatus;

/**
 * Convert a {@link PhiveResult} to JSON and back. The structure is defined by the JSON Schema
 * {@link CPhiveResult#JSON_SCHEMA_PATH}. Reading also understands format version 1.0, as written by
 * {@link PhiveJsonCodecV1}.
 *
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public final class PhiveJsonCodec
{
  private static final Logger LOGGER = LoggerFactory.getLogger (PhiveJsonCodec.class);

  private PhiveJsonCodec ()
  {}

  @Nullable
  public static IJsonObject getAsJson (@Nullable final PhiveResultLocation aLocation)
  {
    if (aLocation == null)
      return null;
    return new JsonObject ().addIfNotNull (CPhiveResult.RESOURCE_ID, aLocation.resourceID ())
                            .addIfNotNull (CPhiveResult.LINE_NUM, aLocation.lineNumber ())
                            .addIfNotNull (CPhiveResult.COLUMN_NUM, aLocation.columnNumber ());
  }

  @Nullable
  public static IJsonObject getAsJson (@Nullable final PhiveResultException aException)
  {
    if (aException == null)
      return null;
    return new JsonObject ().add (CPhiveResult.EXCEPTION_CLASS, aException.className ())
                            .addIfNotNull (CPhiveResult.EXCEPTION_MESSAGE, aException.message ())
                            .add (CPhiveResult.EXCEPTION_STACK_TRACE, aException.stackTrace ());
  }

  @NonNull
  public static IJsonObject getAsJson (@NonNull final PhiveResultItem aItem)
  {
    ValueEnforcer.notNull (aItem, "Item");
    return new JsonObject ().addIfNotNull (CPhiveResult.ERROR_DATETIME,
                                           aItem.errorDateTime () == null ? null
                                                                          : PDTWebDateHelper.getAsStringXSD (aItem.errorDateTime ()))
                            .addIfNotNull (CPhiveResult.ERROR_LEVEL, aItem.errorLevel ())
                            .addIfNotNull (CPhiveResult.ERROR_ID, aItem.errorID ())
                            .addIfNotNull (CPhiveResult.ERROR_FIELD_NAME, aItem.errorFieldName ())
                            .addIfNotNull (CPhiveResult.ERROR_LOCATION, getAsJson (aItem.errorLocation ()))
                            .addIfNotNull (CPhiveResult.TEST, aItem.test ())
                            .addIfNotNull (CPhiveResult.ERROR_TEXT, aItem.errorText ())
                            .addIfNotNull (CPhiveResult.EXCEPTION, getAsJson (aItem.exception ()));
  }

  @NonNull
  public static IJsonObject getAsJson (@NonNull final PhiveResultSource aSource)
  {
    ValueEnforcer.notNull (aSource, "Source");
    return new JsonObject ().add (CPhiveResult.SOURCE_TYPE_ID, aSource.sourceTypeID ())
                            .addIfNotNull (CPhiveResult.SYSTEM_ID, aSource.systemID ())
                            .add (CPhiveResult.PARTIAL_SOURCE, aSource.partialSource ())
                            .addIfNotNull (CPhiveResult.PAYLOAD_BASE64, aSource.payloadBase64 ());
  }

  @NonNull
  public static IJsonObject getAsJson (@NonNull final PhiveResultSourceDocument aDoc)
  {
    ValueEnforcer.notNull (aDoc, "Doc");
    return new JsonObject ().addIfNotNull (CPhiveResult.FILE_NAME, aDoc.fileName ())
                            .add (CPhiveResult.MIME_TYPE, aDoc.mimeType ())
                            .addIfNotNull (CPhiveResult.DESCRIPTION, aDoc.description ())
                            .add (CPhiveResult.SIZE, aDoc.size ())
                            .add (CPhiveResult.SHA256, aDoc.sha256 ());
  }

  @NonNull
  public static IJsonObject getAsJson (@NonNull final PhiveResultVESStatus aStatus)
  {
    ValueEnforcer.notNull (aStatus, "Status");
    return new JsonObject ().add (CPhiveResult.STATUS_LAST_MODIFICATION,
                                  PDTWebDateHelper.getAsStringXSD (aStatus.lastModification ()))
                            .add (CPhiveResult.STATUS_TYPE, aStatus.type ())
                            .addIfNotNull (CPhiveResult.STATUS_VALID_FROM,
                                           aStatus.validFrom () == null ? null
                                                                        : PDTWebDateHelper.getAsStringXSD (aStatus.validFrom ()))
                            .addIfNotNull (CPhiveResult.STATUS_VALID_TO,
                                           aStatus.validTo () == null ? null
                                                                      : PDTWebDateHelper.getAsStringXSD (aStatus.validTo ()))
                            .addIfNotEmpty (CPhiveResult.STATUS_DEPRECATION_REASON, aStatus.deprecationReason ())
                            .addIfNotNull (CPhiveResult.STATUS_REPLACEMENT_VESID, aStatus.replacementVESID ());
  }

  @NonNull
  public static IJsonObject getAsJson (@NonNull final PhiveResultVES aVES)
  {
    ValueEnforcer.notNull (aVES, "VES");
    return new JsonObject ().add (CPhiveResult.VESID, aVES.vesID ())
                            .add (CPhiveResult.NAME, aVES.name ())
                            .add (CPhiveResult.DEPRECATED, aVES.deprecated ())
                            .add (CPhiveResult.STATUS, getAsJson (aVES.status ()));
  }

  @NonNull
  public static IJsonObject getAsJson (@NonNull final PhiveResultLayer aLayer)
  {
    ValueEnforcer.notNull (aLayer, "Layer");
    final IJsonArray aItems = new JsonArray ();
    for (final PhiveResultItem aItem : aLayer.items ())
      aItems.add (getAsJson (aItem));
    return new JsonObject ().add (CPhiveResult.VALIDITY, aLayer.validity ().getID ())
                            .add (CPhiveResult.ARTIFACT_TYPE, aLayer.artifactType ())
                            .addIfNotNull (CPhiveResult.ARTIFACT_PATH_TYPE, aLayer.artifactPathType ())
                            .add (CPhiveResult.ARTIFACT_PATH, aLayer.artifactPath ())
                            .add (CPhiveResult.ITEMS, aItems)
                            .add (CPhiveResult.DURATION_MS, aLayer.durationMS ());
  }

  /**
   * Add all fields of the result to the provided JSON object.
   *
   * @param aTarget
   *        The JSON object to add to. May not be <code>null</code>.
   * @param aResult
   *        The result to add. May not be <code>null</code>.
   */
  public static void applyTo (@NonNull final IJsonObject aTarget, @NonNull final PhiveResult aResult)
  {
    ValueEnforcer.notNull (aTarget, "Target");
    ValueEnforcer.notNull (aResult, "Result");

    final IJsonArray aResults = new JsonArray ();
    for (final PhiveResultLayer aLayer : aResult.results ())
      aResults.add (getAsJson (aLayer));

    aTarget.add (CPhiveResult.FORMAT_VERSION_NAME, aResult.formatVersion ());
    if (aResult.validationDateTime () != null)
      aTarget.add (CPhiveResult.VALIDATION_DATETIME, PDTWebDateHelper.getAsStringXSD (aResult.validationDateTime ()));
    if (aResult.validationSource () != null)
      aTarget.add (CPhiveResult.VALIDATION_SOURCE, getAsJson (aResult.validationSource ()));
    if (aResult.sourceDocument () != null)
      aTarget.add (CPhiveResult.SOURCE_DOCUMENT, getAsJson (aResult.sourceDocument ()));
    if (aResult.ves () != null)
      aTarget.add (CPhiveResult.VES, getAsJson (aResult.ves ()));
    aTarget.add (CPhiveResult.VALIDITY, aResult.validity ().getID ());
    aTarget.add (CPhiveResult.SUCCESS, aResult.success ());
    aTarget.add (CPhiveResult.INTERRUPTED, aResult.interrupted ());
    aTarget.addIfNotNull (CPhiveResult.MOST_SEVERE_ERROR_LEVEL, aResult.mostSevereErrorLevel ());
    aTarget.add (CPhiveResult.RESULTS, aResults);
    aTarget.addIfNotNull (CPhiveResult.DURATION_MS, aResult.durationMS ());
  }

  /**
   * @param aResult
   *        The result to convert. May not be <code>null</code>.
   * @return A new JSON object. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getAsJson (@NonNull final PhiveResult aResult)
  {
    final IJsonObject ret = new JsonObject ();
    applyTo (ret, aResult);
    return ret;
  }

  @Nullable
  public static PhiveResultLocation readLocation (@Nullable final IJsonObject aObj)
  {
    if (aObj == null)
      return null;
    final PhiveResultLocation ret = new PhiveResultLocation (aObj.getAsString (CPhiveResult.RESOURCE_ID),
                                                             aObj.getAsIntObj (CPhiveResult.LINE_NUM),
                                                             aObj.getAsIntObj (CPhiveResult.COLUMN_NUM));
    if (ret.resourceID () == null && ret.lineNumber () == null && ret.columnNumber () == null)
      return null;
    return ret;
  }

  @Nullable
  public static PhiveResultException readException (@Nullable final IJsonObject aObj)
  {
    if (aObj == null)
      return null;
    final String sClassName = aObj.getAsString (CPhiveResult.EXCEPTION_CLASS);
    if (sClassName == null)
      return null;
    return new PhiveResultException (sClassName,
                                     aObj.getAsString (CPhiveResult.EXCEPTION_MESSAGE),
                                     aObj.getAsString (CPhiveResult.EXCEPTION_STACK_TRACE, ""));
  }

  @NonNull
  public static PhiveResultItem readItem (@NonNull final IJsonObject aObj)
  {
    ValueEnforcer.notNull (aObj, "Obj");
    PhiveResultLocation aLocation = readLocation (aObj.getAsObject (CPhiveResult.ERROR_LOCATION));
    if (aLocation == null)
    {
      // Format version 1.0
      aLocation = readLocation (aObj.getAsObject (CPhiveResult.V1_ERROR_LOCATION));
    }
    return new PhiveResultItem (PDTWebDateHelper.getLocalDateTimeFromXSD (aObj.getAsString (CPhiveResult.ERROR_DATETIME)),
                                aObj.getAsString (CPhiveResult.ERROR_LEVEL),
                                aObj.getAsString (CPhiveResult.ERROR_ID),
                                aObj.getAsString (CPhiveResult.ERROR_FIELD_NAME),
                                aLocation,
                                aObj.getAsString (CPhiveResult.TEST),
                                aObj.getAsString (CPhiveResult.ERROR_TEXT),
                                readException (aObj.getAsObject (CPhiveResult.EXCEPTION)));
  }

  @Nullable
  public static PhiveResultSource readSource (@Nullable final IJsonObject aObj)
  {
    if (aObj == null)
      return null;
    final String sSourceTypeID = aObj.getAsString (CPhiveResult.SOURCE_TYPE_ID);
    if (sSourceTypeID == null)
      return null;
    return new PhiveResultSource (sSourceTypeID,
                                  aObj.getAsString (CPhiveResult.SYSTEM_ID),
                                  aObj.getAsBoolean (CPhiveResult.PARTIAL_SOURCE, false),
                                  aObj.getAsString (CPhiveResult.PAYLOAD_BASE64));
  }

  @Nullable
  public static PhiveResultSourceDocument readSourceDocument (@Nullable final IJsonObject aObj)
  {
    if (aObj == null)
      return null;
    final String sMimeType = aObj.getAsString (CPhiveResult.MIME_TYPE);
    final String sSha256 = aObj.getAsString (CPhiveResult.SHA256);
    final long nSize = aObj.getAsLong (CPhiveResult.SIZE, -1);
    if (sMimeType == null || sSha256 == null || nSize < 0)
      return null;
    return new PhiveResultSourceDocument (aObj.getAsString (CPhiveResult.FILE_NAME),
                                          sMimeType,
                                          aObj.getAsString (CPhiveResult.DESCRIPTION),
                                          nSize,
                                          sSha256);
  }

  @Nullable
  public static PhiveResultVES readVES (@Nullable final IJsonObject aObj)
  {
    if (aObj == null)
      return null;
    final String sVESID = aObj.getAsString (CPhiveResult.VESID);
    final String sName = aObj.getAsString (CPhiveResult.NAME);
    final IJsonObject aStatusObj = aObj.getAsObject (CPhiveResult.STATUS);
    if (sVESID == null || sName == null || aStatusObj == null)
      return null;
    final OffsetDateTime aLastModification = PDTWebDateHelper.getOffsetDateTimeFromXSD (aStatusObj.getAsString (CPhiveResult.STATUS_LAST_MODIFICATION));
    final String sType = aStatusObj.getAsString (CPhiveResult.STATUS_TYPE);
    if (aLastModification == null || sType == null)
      return null;
    final PhiveResultVESStatus aStatus = new PhiveResultVESStatus (aLastModification,
                                                                   sType,
                                                                   PDTWebDateHelper.getOffsetDateTimeFromXSD (aStatusObj.getAsString (CPhiveResult.STATUS_VALID_FROM)),
                                                                   PDTWebDateHelper.getOffsetDateTimeFromXSD (aStatusObj.getAsString (CPhiveResult.STATUS_VALID_TO)),
                                                                   aStatusObj.getAsString (CPhiveResult.STATUS_DEPRECATION_REASON),
                                                                   aStatusObj.getAsString (CPhiveResult.STATUS_REPLACEMENT_VESID));
    return new PhiveResultVES (sVESID, sName, aObj.getAsBoolean (CPhiveResult.DEPRECATED, false), aStatus);
  }

  @Nullable
  public static PhiveResultLayer readLayer (@NonNull final IJsonObject aObj)
  {
    ValueEnforcer.notNull (aObj, "Obj");
    EExtendedValidity eValidity = EExtendedValidity.getFromIDOrNull (aObj.getAsString (CPhiveResult.VALIDITY));
    if (eValidity == null)
    {
      // Fallback for data created before phive 12.0.0, where a layer has no validity
      eValidity = PhiveResultHelper.getV1ValidityFromSuccessValue (aObj.getAsString (CPhiveResult.SUCCESS));
    }
    final String sArtifactType = aObj.getAsString (CPhiveResult.ARTIFACT_TYPE);
    final String sArtifactPath = aObj.getAsString (CPhiveResult.ARTIFACT_PATH);
    if (eValidity == null || sArtifactType == null || sArtifactPath == null)
    {
      LOGGER.warn ("A validation layer without validity, artefact type or artefact path is ignored");
      return null;
    }
    final ICommonsList <PhiveResultItem> aItems = new CommonsArrayList <> ();
    final IJsonArray aItemArray = aObj.getAsArray (CPhiveResult.ITEMS);
    if (aItemArray != null)
      for (final IJson aItem : aItemArray)
        if (aItem.isObject ())
          aItems.add (readItem (aItem.getAsObject ()));
    return new PhiveResultLayer (eValidity,
                                 sArtifactType,
                                 aObj.getAsString (CPhiveResult.ARTIFACT_PATH_TYPE),
                                 sArtifactPath,
                                 aItems,
                                 Math.max (0, aObj.getAsLong (CPhiveResult.DURATION_MS, 0)));
  }

  /**
   * Read a result from JSON.
   *
   * @param aJson
   *        The JSON object to read. May be <code>null</code>.
   * @return <code>null</code> if the JSON object is <code>null</code> or contains no results.
   */
  @Nullable
  public static PhiveResult read (@Nullable final IJsonObject aJson)
  {
    if (aJson == null)
      return null;

    final IJsonArray aResultArray = aJson.getAsArray (CPhiveResult.RESULTS);
    if (aResultArray == null)
    {
      LOGGER.warn ("The JSON object contains no validation results");
      return null;
    }

    // No format version means format version 1.0
    final String sFormatVersion = aJson.getAsString (CPhiveResult.FORMAT_VERSION_NAME,
                                                     CPhiveResult.FORMAT_VERSION_V1);
    if (!CPhiveResult.FORMAT_VERSION.equals (sFormatVersion) && !CPhiveResult.FORMAT_VERSION_V1.equals (sFormatVersion))
      LOGGER.warn ("Reading validation results with the format version '" +
                   sFormatVersion +
                   "' - only '" +
                   CPhiveResult.FORMAT_VERSION_V1 +
                   "' and '" +
                   CPhiveResult.FORMAT_VERSION +
                   "' are fully supported");

    final ICommonsList <PhiveResultLayer> aLayers = new CommonsArrayList <> ();
    for (final IJson aResult : aResultArray)
      if (aResult.isObject ())
      {
        final PhiveResultLayer aLayer = readLayer (aResult.getAsObject ());
        if (aLayer != null)
          aLayers.add (aLayer);
      }

    final boolean bSuccess = aJson.getAsBoolean (CPhiveResult.SUCCESS, false);
    EExtendedValidity eValidity = EExtendedValidity.getFromIDOrNull (aJson.getAsString (CPhiveResult.VALIDITY));
    if (eValidity == null)
      eValidity = bSuccess ? EExtendedValidity.VALID : EExtendedValidity.INVALID;
    final long nDurationMS = aJson.getAsLong (CPhiveResult.DURATION_MS, -1);

    return new PhiveResult (sFormatVersion,
                            PDTWebDateHelper.getOffsetDateTimeFromXSD (aJson.getAsString (CPhiveResult.VALIDATION_DATETIME)),
                            readSource (aJson.getAsObject (CPhiveResult.VALIDATION_SOURCE)),
                            readSourceDocument (aJson.getAsObject (CPhiveResult.SOURCE_DOCUMENT)),
                            readVES (aJson.getAsObject (CPhiveResult.VES)),
                            eValidity,
                            bSuccess,
                            aJson.getAsBoolean (CPhiveResult.INTERRUPTED, false),
                            aJson.getAsString (CPhiveResult.MOST_SEVERE_ERROR_LEVEL),
                            aLayers,
                            nDurationMS >= 0 ? Long.valueOf (nDurationMS) : null);
  }
}
