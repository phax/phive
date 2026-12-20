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

import java.net.MalformedURLException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.level.IErrorLevel;
import com.helger.io.resource.ClassPathResource;
import com.helger.io.resource.FileSystemResource;
import com.helger.io.resource.IReadableResource;
import com.helger.io.resource.URLResource;
import com.helger.io.resource.inmemory.IMemoryReadableResource;
import com.helger.io.resource.inmemory.ReadableResourceByteArray;
import com.helger.io.resource.wrapped.IWrappedReadableResource;
import com.helger.phive.api.severity.PhiveSeverityHelper;
import com.helger.phive.api.source.IValidationSource;
import com.helger.phive.api.source.IValidationSourceBinary;
import com.helger.phive.api.source.ValidationSourceBinary;
import com.helger.phive.api.validity.EExtendedValidity;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXMLReadableResource;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Contains stateless phive result helper methods.
 *
 * @author Philip Helger
 */
@Immutable
public final class PhiveResultHelper
{
  public static final String VALUE_ERRORLEVEL_SUCCESS = "SUCCESS";
  public static final String VALUE_ERRORLEVEL_WARN = "WARN";
  public static final String VALUE_ERRORLEVEL_ERROR = "ERROR";

  private static final Logger LOGGER = LoggerFactory.getLogger (PhiveResultHelper.class);

  private PhiveResultHelper ()
  {}

  /**
   * Get the string of the error level. One of <code>"ERROR"</code>, <code>"WARN"</code> or
   * <code>"SUCCESS"</code>.<br>
   * See {@link #VALUE_ERRORLEVEL_SUCCESS}, {@link #VALUE_ERRORLEVEL_WARN},
   * {@link #VALUE_ERRORLEVEL_ERROR}
   *
   * @param aErrorLevel
   *        The error level to convert. May not be <code>null</code>.
   * @return A non-<code>null</code> value string.
   */
  @NonNull
  @Nonempty
  public static String getErrorLevelValue (@NonNull final IErrorLevel aErrorLevel)
  {
    ValueEnforcer.notNull (aErrorLevel, "ErrorLevel");

    if (PhiveSeverityHelper.isConsideredError (aErrorLevel))
      return VALUE_ERRORLEVEL_ERROR;
    if (PhiveSeverityHelper.isConsideredWarning (aErrorLevel))
      return VALUE_ERRORLEVEL_WARN;
    return VALUE_ERRORLEVEL_SUCCESS;
  }

  @Nullable
  public static IErrorLevel getAsErrorLevel (@Nullable final String sErrorLevel)
  {
    if (VALUE_ERRORLEVEL_ERROR.equals (sErrorLevel))
      return EErrorLevel.ERROR;
    if (VALUE_ERRORLEVEL_WARN.equals (sErrorLevel))
      return EErrorLevel.WARN;
    if (VALUE_ERRORLEVEL_SUCCESS.equals (sErrorLevel))
      return EErrorLevel.INFO;
    return null;
  }

  /**
   * Get the tri-state <code>success</code> value of a layer in format version 1.0.
   *
   * @param eValidity
   *        The validity of the layer. May not be <code>null</code>.
   * @return {@link CPhiveResult#V1_SUCCESS_UNDEFINED} for a skipped, not applicable or unclear
   *         layer, {@link CPhiveResult#V1_SUCCESS_TRUE} for a valid layer and
   *         {@link CPhiveResult#V1_SUCCESS_FALSE} for an invalid layer.
   * @since 13.0.2
   */
  @NonNull
  @Nonempty
  public static String getV1SuccessValue (@NonNull final EExtendedValidity eValidity)
  {
    ValueEnforcer.notNull (eValidity, "Validity");

    if (eValidity.isUndefined ())
      return CPhiveResult.V1_SUCCESS_UNDEFINED;
    return eValidity.isValid () ? CPhiveResult.V1_SUCCESS_TRUE : CPhiveResult.V1_SUCCESS_FALSE;
  }

  /**
   * Get the validity of a layer from its tri-state <code>success</code> value of format version
   * 1.0. This is only needed for data created before phive 12.0.0, where a layer has no
   * <code>validity</code>. Like phive 12.x, an undefined value is considered as skipped.
   *
   * @param sSuccess
   *        The tri-state <code>success</code> value. May be <code>null</code>.
   * @return {@link EExtendedValidity#VALID} for {@link CPhiveResult#V1_SUCCESS_TRUE},
   *         {@link EExtendedValidity#INVALID} for {@link CPhiveResult#V1_SUCCESS_FALSE},
   *         {@link EExtendedValidity#SKIPPED} for {@link CPhiveResult#V1_SUCCESS_UNDEFINED} and
   *         <code>null</code> for any other value.
   * @since 13.0.3
   */
  @Nullable
  public static EExtendedValidity getV1ValidityFromSuccessValue (@Nullable final String sSuccess)
  {
    if (sSuccess == null)
      return null;
    return switch (sSuccess)
    {
      case CPhiveResult.V1_SUCCESS_TRUE -> EExtendedValidity.VALID;
      case CPhiveResult.V1_SUCCESS_FALSE -> EExtendedValidity.INVALID;
      case CPhiveResult.V1_SUCCESS_UNDEFINED -> EExtendedValidity.SKIPPED;
      default -> null;
    };
  }

  @NonNull
  @Nonempty
  public static String getArtifactPathType (@NonNull final IReadableResource aRes)
  {
    return switch (aRes)
    {
      case final ClassPathResource aCPRes -> CPhiveResult.ARTIFACT_PATH_TYPE_CLASSPATH;
      case final FileSystemResource aFSRes -> CPhiveResult.ARTIFACT_PATH_TYPE_FILE;
      case final URLResource aURLRes -> CPhiveResult.ARTIFACT_PATH_TYPE_URL;
      case final IMemoryReadableResource aMemRes -> CPhiveResult.ARTIFACT_PATH_TYPE_IN_MEMORY;
      case final IWrappedReadableResource aWrappedRes -> CPhiveResult.ARTIFACT_PATH_TYPE_WRAPPED;
      case null, default -> CPhiveResult.ARTIFACT_PATH_TYPE_UNKNOWN;
    };
  }

  @Nullable
  public static IReadableResource getAsValidationResource (@Nullable final String sArtefactPathType,
                                                           @Nullable final String sArtefactPath)
  {
    if (StringHelper.isEmpty (sArtefactPathType))
      return null;
    if (StringHelper.isEmpty (sArtefactPath))
      return null;

    if (CPhiveResult.ARTIFACT_PATH_TYPE_FILE.equals (sArtefactPathType))
      return new FileSystemResource (sArtefactPath);

    if (CPhiveResult.ARTIFACT_PATH_TYPE_URL.equals (sArtefactPathType))
      try
      {
        return new URLResource (sArtefactPath);
      }
      catch (final MalformedURLException ex)
      {
        LOGGER.warn ("Failed to convert artefact path '" + sArtefactPath + "' to a URL: " + ex.getMessage ());
        return null;
      }

    // Default to class path
    return new ClassPathResource (sArtefactPath);
  }

  @Nullable
  public static IValidationSource createValidationSource (@Nullable final String sValidationSourceTypeID,
                                                          @Nullable final String sSystemID,
                                                          final boolean bIsPartialSource,
                                                          @Nullable final byte [] aPayloadBytes)
  {
    if (StringHelper.isEmpty (sValidationSourceTypeID))
      return null;
    if (aPayloadBytes == null)
      return null;

    return switch (sValidationSourceTypeID)
    {
      case IValidationSourceBinary.VALIDATION_SOURCE_TYPE -> bIsPartialSource ? ValidationSourceBinary.createPartial (sSystemID,
                                                                                                                      aPayloadBytes)
                                                                              : ValidationSourceBinary.create (sSystemID,
                                                                                                               aPayloadBytes);
      case IValidationSourceXML.VALIDATION_SOURCE_TYPE ->
          // Keep the original bytes if possible, so that they can be written again unchanged
          bIsPartialSource ? new ValidationSourceXML (sSystemID, () -> DOMReader.readXMLDOM (aPayloadBytes), true)
                           : new ValidationSourceXMLReadableResource (new ReadableResourceByteArray (aPayloadBytes),
                                                                      sSystemID);
      default ->
      {
        LOGGER.warn ("Unsupported Validation Source Type ID '" + sValidationSourceTypeID + "'");
        yield null;
      }
    };
  }
}
