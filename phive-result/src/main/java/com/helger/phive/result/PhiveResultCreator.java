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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.base.codec.base64.Base64OutputStream;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.nonblocking.NonBlockingByteArrayOutputStream;
import com.helger.base.location.ILocation;
import com.helger.base.rt.StackTraceHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.phive.api.artefact.IValidationArtefact;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.executorset.status.IValidationExecutorSetStatus;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.result.ValidationSourceDocument;
import com.helger.phive.api.result.ValidationSummary;
import com.helger.phive.api.source.IValidationSource;
import com.helger.phive.api.validity.EExtendedValidity;
import com.helger.phive.result.exception.PhiveRestoredException;
import com.helger.phive.result.model.PhiveResult;
import com.helger.phive.result.model.PhiveResultException;
import com.helger.phive.result.model.PhiveResultItem;
import com.helger.phive.result.model.PhiveResultLayer;
import com.helger.phive.result.model.PhiveResultLocation;
import com.helger.phive.result.model.PhiveResultSource;
import com.helger.phive.result.model.PhiveResultSourceDocument;
import com.helger.phive.result.model.PhiveResultVES;
import com.helger.phive.result.model.PhiveResultVESStatus;
import com.helger.schematron.svrl.SVRLResourceError;

/**
 * Create the format independent {@link PhiveResult} from a {@link ValidationResultList}. The result
 * can then be written with the JSON or XML codec. By default the validation source is described
 * (type, system ID, partial or not), but its content is not contained, to keep the result small.
 *
 * @author Philip Helger
 * @since 13.0.0 (replaces <code>JsonValidationResultListHelper</code> and
 *        <code>XMLValidationResultListHelper</code>)
 */
@NotThreadSafe
public class PhiveResultCreator
{
  /** By default the validation source is described */
  public static final boolean DEFAULT_INCLUDE_VALIDATION_SOURCE = true;
  /** By default the content of the validation source is not contained */
  public static final boolean DEFAULT_INCLUDE_VALIDATION_SOURCE_PAYLOAD = false;

  private static final Logger LOGGER = LoggerFactory.getLogger (PhiveResultCreator.class);

  private IValidationExecutorSet <?> m_aVES;
  private boolean m_bIncludeValidationSource = DEFAULT_INCLUDE_VALIDATION_SOURCE;
  private boolean m_bIncludeValidationSourcePayload = DEFAULT_INCLUDE_VALIDATION_SOURCE_PAYLOAD;
  private ValidationSourceDocument m_aSourceDocument;

  public PhiveResultCreator ()
  {}

  /**
   * @param a
   *        The VES that was used for validation. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public PhiveResultCreator ves (@Nullable final IValidationExecutorSet <?> a)
  {
    m_aVES = a;
    return this;
  }

  /**
   * @param b
   *        <code>true</code> to describe the validation source (type, system ID, partial or not),
   *        <code>false</code> to omit it. Default is {@link #DEFAULT_INCLUDE_VALIDATION_SOURCE}.
   * @return this for chaining
   */
  @NonNull
  public PhiveResultCreator includeValidationSource (final boolean b)
  {
    m_bIncludeValidationSource = b;
    return this;
  }

  /**
   * @param b
   *        <code>true</code> to contain the Base64 encoded content of the validation source, so
   *        that it can be restored. This is created in memory and may be large. Only used if the
   *        validation source is included. Default is
   *        {@link #DEFAULT_INCLUDE_VALIDATION_SOURCE_PAYLOAD}.
   * @return this for chaining
   */
  @NonNull
  public PhiveResultCreator includeValidationSourcePayload (final boolean b)
  {
    m_bIncludeValidationSourcePayload = b;
    return this;
  }

  /**
   * @param a
   *        The source document, whose metadata (file name, MIME type, description, size and SHA-256
   *        hash) should be contained. The content is not contained. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public PhiveResultCreator sourceDocument (@Nullable final ValidationSourceDocument a)
  {
    m_aSourceDocument = a;
    return this;
  }

  /**
   * @param aLocation
   *        The location to convert. May be <code>null</code>.
   * @return <code>null</code> if no location information is present.
   */
  @Nullable
  public static PhiveResultLocation createLocation (@Nullable final ILocation aLocation)
  {
    if (aLocation == null || !aLocation.isAnyInformationPresent ())
      return null;
    return new PhiveResultLocation (aLocation.hasResourceID () ? aLocation.getResourceID () : null,
                                    aLocation.hasLineNumber () ? Integer.valueOf (aLocation.getLineNumber ()) : null,
                                    aLocation.hasColumnNumber () ? Integer.valueOf (aLocation.getColumnNumber ())
                                                                 : null);
  }

  /**
   * @param t
   *        The exception to convert. May be <code>null</code>.
   * @return <code>null</code> if no exception is present.
   */
  @Nullable
  public static PhiveResultException createException (@Nullable final Throwable t)
  {
    if (t == null)
      return null;
    if (t instanceof final PhiveRestoredException aRestoredEx)
      return new PhiveResultException (aRestoredEx.getClassName (),
                                       aRestoredEx.getMessage (),
                                       String.join ("\n", aRestoredEx.getAllStackTraceLines ()));
    return new PhiveResultException (t.getClass ().getName (), t.getMessage (), StackTraceHelper.getStackAsString (t));
  }

  /**
   * @param aError
   *        The error to convert. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The locale to resolve the error text. May not be <code>null</code>.
   * @return The new item. Never <code>null</code>.
   */
  @NonNull
  public static PhiveResultItem createItem (@NonNull final IError aError, @NonNull final Locale aDisplayLocale)
  {
    ValueEnforcer.notNull (aError, "Error");
    ValueEnforcer.notNull (aDisplayLocale, "DisplayLocale");
    return new PhiveResultItem (aError.getErrorDateTime (),
                                PhiveResultHelper.getErrorLevelValue (aError.getErrorLevel ()),
                                aError.getErrorID (),
                                aError.getErrorFieldName (),
                                aError.hasErrorLocation () ? createLocation (aError.getErrorLocation ()) : null,
                                aError instanceof final SVRLResourceError aSVRLError ? aSVRLError.getTest () : null,
                                aError.getErrorText (aDisplayLocale),
                                createException (aError.getLinkedException ()));
  }

  /**
   * @param aSource
   *        The validation source. May not be <code>null</code>.
   * @param bWithPayload
   *        <code>true</code> to contain the Base64 encoded content.
   * @return The new object. Never <code>null</code>.
   */
  @NonNull
  public static PhiveResultSource createValidationSource (@NonNull final IValidationSource aSource,
                                                          final boolean bWithPayload)
  {
    ValueEnforcer.notNull (aSource, "Source");
    String sPayloadBase64 = null;
    if (bWithPayload)
    {
      try (final NonBlockingByteArrayOutputStream aBAOS = new NonBlockingByteArrayOutputStream ();
           final Base64OutputStream aB64OS = new Base64OutputStream (aBAOS))
      {
        aSource.writeTo (aB64OS);
        aB64OS.flushBase64 ();
        sPayloadBase64 = aBAOS.getAsString (StandardCharsets.ISO_8859_1);
      }
      catch (final IOException ex)
      {
        LOGGER.error ("Failed to Base64 encode the payload of the validation source", ex);
      }
    }
    return new PhiveResultSource (aSource.getValidationSourceTypeID (),
                                  aSource.getSystemID (),
                                  aSource.isPartialSource (),
                                  sPayloadBase64);
  }

  /**
   * @param aVES
   *        The VES. May not be <code>null</code>.
   * @return The new object. Never <code>null</code>.
   */
  @NonNull
  public static PhiveResultVES createVES (@NonNull final IValidationExecutorSet <?> aVES)
  {
    ValueEnforcer.notNull (aVES, "VES");
    final IValidationExecutorSetStatus aStatus = aVES.getStatus ();
    return new PhiveResultVES (aVES.getID ().getAsSingleID (),
                               aVES.getDisplayName (),
                               aStatus.isDeprecated (),
                               new PhiveResultVESStatus (aStatus.getStatusLastModification (),
                                                         aStatus.getType ().getID (),
                                                         aStatus.getValidFrom (),
                                                         aStatus.getValidTo (),
                                                         aStatus.getDeprecationReason (),
                                                         aStatus.hasReplacementVESID () ? aStatus.getReplacementVESID ()
                                                                                                 .getAsSingleID ()
                                                                                        : null));
  }

  /**
   * Create the result object.
   *
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The locale to resolve the error texts. May not be <code>null</code>.
   * @return The new result object. Never <code>null</code>.
   */
  @NonNull
  public PhiveResult create (@NonNull final ValidationResultList aValidationResultList,
                             @NonNull final Locale aDisplayLocale)
  {
    ValueEnforcer.notNull (aValidationResultList, "ValidationResultList");
    ValueEnforcer.notNull (aDisplayLocale, "DisplayLocale");

    final ICommonsList <PhiveResultLayer> aLayers = new CommonsArrayList <> ();
    for (final ValidationResult aVR : aValidationResultList)
    {
      final IValidationArtefact aVA = aVR.getValidationArtefact ();
      final ICommonsList <PhiveResultItem> aItems = new CommonsArrayList <> ();
      for (final IError aError : aVR.getErrorList ())
        aItems.add (createItem (aError, aDisplayLocale));
      aLayers.add (new PhiveResultLayer (aVR.getValidity (),
                                         aVA.getValidationType ().getID (),
                                         PhiveResultHelper.getArtifactPathType (aVA.getRuleResource ()),
                                         aVA.getRuleResourcePath (),
                                         aItems,
                                         aVR.getDurationMS ()));
    }

    final ValidationSummary aSummary = ValidationSummary.create (aValidationResultList);
    final EExtendedValidity eOverallValidity = aValidationResultList.getOverallValidity ();
    return new PhiveResult (CPhiveResult.FORMAT_VERSION,
                            aValidationResultList.getValidationDateTime (),
                            m_bIncludeValidationSource && aValidationResultList.hasValidationSource ()
                                                                                                       ? createValidationSource (aValidationResultList.getValidationSource (),
                                                                                                                                 m_bIncludeValidationSourcePayload)
                                                                                                       : null,
                            m_aSourceDocument == null ? null : PhiveResultSourceDocument.create (m_aSourceDocument),
                            m_aVES == null ? null : createVES (m_aVES),
                            eOverallValidity,
                            eOverallValidity.isValid (),
                            aSummary.isValidationInterrupted (),
                            PhiveResultHelper.getErrorLevelValue (aSummary.getMostSevereErrorLevel ()),
                            aLayers,
                            aValidationResultList.hasValidationDuration () ? Long.valueOf (aValidationResultList.getValidationDuration ()
                                                                                                                .toMillis ())
                                                                           : null);
  }

  /**
   * Create a result object for a global error, that occurred before the validation itself, e.g.
   * because of an invalid input parameter.
   *
   * @param sErrorMsg
   *        The error message. May not be <code>null</code>.
   * @param nDurationMilliseconds
   *        The duration until the error occurred. Must be &ge; 0.
   * @return The new result object. Never <code>null</code>.
   */
  @NonNull
  public static PhiveResult createGlobalError (@NonNull final String sErrorMsg,
                                               @Nonnegative final long nDurationMilliseconds)
  {
    ValueEnforcer.notNull (sErrorMsg, "ErrorMsg");
    ValueEnforcer.isGE0 (nDurationMilliseconds, "DurationMilliseconds");

    final String sErrorLevel = PhiveResultHelper.getErrorLevelValue (EErrorLevel.ERROR);
    final PhiveResultItem aItem = new PhiveResultItem (null, sErrorLevel, null, null, null, null, sErrorMsg, null);
    final PhiveResultLayer aLayer = new PhiveResultLayer (EExtendedValidity.INVALID,
                                                          CPhiveResult.ARTIFACT_TYPE_INPUT_PARAMETER,
                                                          null,
                                                          CPhiveResult.ARTIFACT_PATH_NONE,
                                                          new CommonsArrayList <> (aItem),
                                                          nDurationMilliseconds);
    return new PhiveResult (CPhiveResult.FORMAT_VERSION,
                            null,
                            null,
                            null,
                            null,
                            EExtendedValidity.INVALID,
                            false,
                            false,
                            sErrorLevel,
                            new CommonsArrayList <> (aLayer),
                            Long.valueOf (nDurationMilliseconds));
  }
}
