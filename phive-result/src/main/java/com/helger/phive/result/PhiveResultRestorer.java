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

import java.time.Duration;
import java.util.function.Function;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.codec.base64.Base64;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.location.ILocation;
import com.helger.base.location.SimpleLocation;
import com.helger.base.string.StringHelper;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.level.IErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diagnostics.error.text.ConstantHasErrorText;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.io.resource.IReadableResource;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.IValidationType;
import com.helger.phive.api.artefact.ValidationArtefact;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.executorset.IValidationExecutorSetRegistry;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.source.IValidationSource;
import com.helger.phive.result.exception.PhiveRestoredException;
import com.helger.phive.result.model.PhiveResult;
import com.helger.phive.result.model.PhiveResultException;
import com.helger.phive.result.model.PhiveResultItem;
import com.helger.phive.result.model.PhiveResultLayer;
import com.helger.phive.result.model.PhiveResultLocation;
import com.helger.phive.result.model.PhiveResultSource;
import com.helger.schematron.svrl.SVRLResourceError;

/**
 * Convert a {@link PhiveResult} that was read from JSON or XML back into the phive data model.
 *
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public final class PhiveResultRestorer
{
  private static final Logger LOGGER = LoggerFactory.getLogger (PhiveResultRestorer.class);

  private PhiveResultRestorer ()
  {}

  /**
   * @param aLocation
   *        The location to convert. May be <code>null</code>.
   * @return <code>null</code> if no location is present.
   */
  @Nullable
  public static ILocation getAsLocation (@Nullable final PhiveResultLocation aLocation)
  {
    if (aLocation == null)
      return null;
    return new SimpleLocation (aLocation.resourceID (),
                               aLocation.lineNumber () == null ? ILocation.ILLEGAL_NUMBER
                                                               : aLocation.lineNumber ().intValue (),
                               aLocation.columnNumber () == null ? ILocation.ILLEGAL_NUMBER
                                                                 : aLocation.columnNumber ().intValue ());
  }

  /**
   * @param aException
   *        The exception to convert. May be <code>null</code>.
   * @return <code>null</code> if no exception is present.
   */
  @Nullable
  public static PhiveRestoredException getAsException (@Nullable final PhiveResultException aException)
  {
    if (aException == null)
      return null;
    return new PhiveRestoredException (aException.className (),
                                       aException.message (),
                                       StringHelper.getExploded ('\n', aException.stackTrace ()));
  }

  /**
   * @param aItem
   *        The item to convert. May not be <code>null</code>.
   * @return A {@link SVRLResourceError} if a test is present, a {@link SingleError} otherwise.
   *         Never <code>null</code>.
   */
  @NonNull
  public static IError getAsError (@NonNull final PhiveResultItem aItem)
  {
    ValueEnforcer.notNull (aItem, "Item");
    final IErrorLevel aErrorLevel = PhiveResultHelper.getAsErrorLevel (aItem.errorLevel ());
    final ILocation aErrorLocation = getAsLocation (aItem.errorLocation ());
    final PhiveRestoredException aLinkedException = getAsException (aItem.exception ());
    if (aItem.test () != null)
      return new SVRLResourceError (aItem.errorDateTime (),
                                    aErrorLevel,
                                    aItem.errorID (),
                                    aItem.errorFieldName (),
                                    aErrorLocation,
                                    new ConstantHasErrorText (aItem.errorText ()),
                                    aLinkedException,
                                    aItem.test ());
    return new SingleError (aItem.errorDateTime (),
                            aErrorLevel,
                            aItem.errorID (),
                            aItem.errorFieldName (),
                            aErrorLocation,
                            new ConstantHasErrorText (aItem.errorText ()),
                            aLinkedException);
  }

  /**
   * Restore the validation source.
   *
   * @param aSource
   *        The validation source of the result. May be <code>null</code>.
   * @param aValidationSourceRestorer
   *        The restorer for the validation source. May not be <code>null</code>.
   * @return <code>null</code> if no source is present, if it has no payload or if it cannot be
   *         restored.
   */
  @Nullable
  public static IValidationSource getAsValidationSource (@Nullable final PhiveResultSource aSource,
                                                         @NonNull final IValidationSourceRestorer aValidationSourceRestorer)
  {
    ValueEnforcer.notNull (aValidationSourceRestorer, "ValidationSourceRestorer");
    if (aSource == null || aSource.payloadBase64 () == null)
      return null;

    final byte [] aPayloadBytes = Base64.safeDecode (aSource.payloadBase64 ());
    if (aPayloadBytes == null)
    {
      LOGGER.warn ("Failed to Base64 decode the payload of the validation source");
      return null;
    }
    return aValidationSourceRestorer.restoreValidationSource (aSource.sourceTypeID (),
                                                              aSource.systemID (),
                                                              aSource.partialSource (),
                                                              aPayloadBytes);
  }

  /**
   * Convert the result into a {@link ValidationResultList}, resolving only the validation types of
   * {@link EValidationType} and restoring only the validation sources supported by
   * {@link PhiveResultHelper#createValidationSource(String, String, boolean, byte[])}.
   *
   * @param aResult
   *        The result to convert. May not be <code>null</code>.
   * @return The validation result list. Never <code>null</code>.
   */
  @NonNull
  public static ValidationResultList getAsValidationResultList (@NonNull final PhiveResult aResult)
  {
    return getAsValidationResultList (aResult,
                                      EValidationType::getFromIDOrNull,
                                      PhiveResultHelper::createValidationSource);
  }

  /**
   * Convert the result into a {@link ValidationResultList}. Layers whose validation type or
   * artefact cannot be resolved are not contained.
   *
   * @param aResult
   *        The result to convert. May not be <code>null</code>.
   * @param aValidationTypeResolver
   *        The resolver from the validation type ID to the validation type. May not be
   *        <code>null</code>.
   * @param aValidationSourceRestorer
   *        The restorer for the validation source. May not be <code>null</code>.
   * @return The validation result list. Never <code>null</code>.
   */
  @NonNull
  public static ValidationResultList getAsValidationResultList (@NonNull final PhiveResult aResult,
                                                                @NonNull final Function <String, IValidationType> aValidationTypeResolver,
                                                                @NonNull final IValidationSourceRestorer aValidationSourceRestorer)
  {
    ValueEnforcer.notNull (aResult, "Result");
    ValueEnforcer.notNull (aValidationTypeResolver, "ValidationTypeResolver");
    ValueEnforcer.notNull (aValidationSourceRestorer, "ValidationSourceRestorer");

    final ValidationResultList ret = new ValidationResultList (getAsValidationSource (aResult.validationSource (),
                                                                                      aValidationSourceRestorer),
                                                               aResult.validationDateTime ());
    if (aResult.durationMS () != null)
      ret.setValidationDuration (Duration.ofMillis (aResult.durationMS ().longValue ()));

    for (final PhiveResultLayer aLayer : aResult.results ())
    {
      final IValidationType aValidationType = aValidationTypeResolver.apply (aLayer.artifactType ());
      if (aValidationType == null)
      {
        LOGGER.warn ("Failed to resolve the validation type '" + aLayer.artifactType () + "' - ignoring the layer");
        continue;
      }
      final IReadableResource aRes = PhiveResultHelper.getAsValidationResource (aLayer.artifactPathType (),
                                                                                aLayer.artifactPath ());
      if (aRes == null)
      {
        LOGGER.warn ("Failed to resolve the validation artefact '" +
                     aLayer.artifactPathType () +
                     "' with path '" +
                     aLayer.artifactPath () +
                     "' - ignoring the layer");
        continue;
      }
      final ValidationArtefact aVA = new ValidationArtefact (aValidationType, aRes);

      if (aLayer.validity ().isSkipped ())
        ret.add (ValidationResult.createSkippedResult (aVA));
      else
      {
        final ErrorList aErrorList = new ErrorList ();
        for (final PhiveResultItem aItem : aLayer.items ())
          aErrorList.add (getAsError (aItem));
        ret.add (new ValidationResult (aVA, aErrorList, aLayer.validity (), Duration.ofMillis (aLayer.durationMS ())));
      }
    }
    return ret;
  }

  /**
   * Get the VES of the result from the registry.
   *
   * @param <T>
   *        The validation source type
   * @param aRegistry
   *        The registry to look up the VES. May not be <code>null</code>.
   * @param aResult
   *        The result. May be <code>null</code>.
   * @return <code>null</code> if the result contains no VES or if it is not registered.
   */
  @Nullable
  public static <T extends IValidationSource> IValidationExecutorSet <T> getAsVES (@NonNull final IValidationExecutorSetRegistry <T> aRegistry,
                                                                                   @Nullable final PhiveResult aResult)
  {
    ValueEnforcer.notNull (aRegistry, "Registry");
    if (aResult == null || aResult.ves () == null)
      return null;
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull (aResult.ves ().vesID ());
    return aVESID == null ? null : aRegistry.getOfID (aVESID);
  }
}
