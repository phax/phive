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

import java.util.Locale;
import java.util.function.Function;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.diagnostics.error.IError;
import com.helger.json.IJsonObject;
import com.helger.phive.api.IValidationType;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.executorset.IValidationExecutorSetRegistry;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.source.IValidationSource;
import com.helger.phive.result.IValidationSourceRestorer;
import com.helger.phive.result.PhiveResultCreator;
import com.helger.phive.result.PhiveResultRestorer;
import com.helger.phive.result.model.PhiveResult;

/**
 * A utility class to create a common JSON representation of a PHIVE result and to read it back.
 * This is a facade on {@link PhiveResultCreator}, {@link PhiveJsonCodec} and
 * {@link PhiveResultRestorer} - use them directly for more control (e.g. to contain the content of
 * the validation source or the metadata of the source document).
 *
 * @author Philip Helger
 * @since 5.2.5
 */
@Immutable
public final class PhiveJsonHelper
{
  private PhiveJsonHelper ()
  {}

  /**
   * Get the JSON representation of a single error.
   *
   * @param aError
   *        The error to convert. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The locale to resolve the error text. May not be <code>null</code>.
   * @return The JSON representation. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getJsonError (@NonNull final IError aError, @NonNull final Locale aDisplayLocale)
  {
    return PhiveJsonCodec.getAsJson (PhiveResultCreator.createItem (aError, aDisplayLocale));
  }

  /**
   * Get the JSON representation of a VES.
   *
   * @param aVES
   *        The VES to convert. May not be <code>null</code>.
   * @return The JSON representation. Never <code>null</code>.
   */
  @NonNull
  public static IJsonObject getJsonVES (@NonNull final IValidationExecutorSet <?> aVES)
  {
    return PhiveJsonCodec.getAsJson (PhiveResultCreator.createVES (aVES));
  }

  /**
   * Add a global error to the response, that occurred before the validation itself.
   *
   * @param aResponse
   *        The response JSON to add to. May not be <code>null</code>.
   * @param sErrorMsg
   *        The error message. May not be <code>null</code>.
   * @param nDurationMilliseconds
   *        The duration until the error occurred. Must be &ge; 0.
   */
  public static void applyGlobalError (@NonNull final IJsonObject aResponse,
                                       @NonNull final String sErrorMsg,
                                       @Nonnegative final long nDurationMilliseconds)
  {
    ValueEnforcer.notNull (aResponse, "Response");
    PhiveJsonCodec.applyTo (aResponse, PhiveResultCreator.createGlobalError (sErrorMsg, nDurationMilliseconds));
  }

  /**
   * Add the validation results to the response. The validation source is described without its
   * content.
   *
   * @param aResponse
   *        The response JSON to add to. May not be <code>null</code>.
   * @param aVES
   *        The VES that was used to validate. May be <code>null</code>.
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The display locale to be used. May not be <code>null</code>.
   */
  public static void applyValidationResultList (@NonNull final IJsonObject aResponse,
                                                @Nullable final IValidationExecutorSet <?> aVES,
                                                @NonNull final ValidationResultList aValidationResultList,
                                                @NonNull final Locale aDisplayLocale)
  {
    ValueEnforcer.notNull (aResponse, "Response");
    PhiveJsonCodec.applyTo (aResponse,
                            new PhiveResultCreator ().ves (aVES).create (aValidationResultList, aDisplayLocale));
  }

  /**
   * Add a global error to the response, that occurred before the validation itself, in the layout
   * of format version 1.0 (as created before v13.0.0).
   *
   * @param aResponse
   *        The response JSON to add to. May not be <code>null</code>.
   * @param sErrorMsg
   *        The error message. May not be <code>null</code>.
   * @param nDurationMilliseconds
   *        The duration until the error occurred. Must be &ge; 0.
   * @since 13.0.2
   * @see PhiveJsonCodecV1
   */
  public static void applyGlobalErrorV1 (@NonNull final IJsonObject aResponse,
                                         @NonNull final String sErrorMsg,
                                         @Nonnegative final long nDurationMilliseconds)
  {
    ValueEnforcer.notNull (aResponse, "Response");
    PhiveJsonCodecV1.applyTo (aResponse, PhiveResultCreator.createGlobalError (sErrorMsg, nDurationMilliseconds));
  }

  /**
   * Add the validation results to the response in the layout of format version 1.0 (as created
   * before v13.0.0). The validation source is described without its content.
   *
   * @param aResponse
   *        The response JSON to add to. May not be <code>null</code>.
   * @param aVES
   *        The VES that was used to validate. May be <code>null</code>.
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The display locale to be used. May not be <code>null</code>.
   * @since 13.0.2
   * @see PhiveJsonCodecV1
   */
  public static void applyValidationResultListV1 (@NonNull final IJsonObject aResponse,
                                                  @Nullable final IValidationExecutorSet <?> aVES,
                                                  @NonNull final ValidationResultList aValidationResultList,
                                                  @NonNull final Locale aDisplayLocale)
  {
    ValueEnforcer.notNull (aResponse, "Response");
    PhiveJsonCodecV1.applyTo (aResponse,
                              new PhiveResultCreator ().ves (aVES).create (aValidationResultList, aDisplayLocale));
  }

  /**
   * Read a single error.
   *
   * @param aObj
   *        The JSON to read. May not be <code>null</code>.
   * @return The error. Never <code>null</code>.
   */
  @NonNull
  public static IError getAsIError (@NonNull final IJsonObject aObj)
  {
    return PhiveResultRestorer.getAsError (PhiveJsonCodec.readItem (aObj));
  }

  /**
   * Get the VES of the result from the registry.
   *
   * @param <T>
   *        The validation source type
   * @param aRegistry
   *        The registry to look up the VES. May not be <code>null</code>.
   * @param aJson
   *        The JSON of the complete result. May be <code>null</code>.
   * @return <code>null</code> if the result contains no VES or if it is not registered.
   */
  @Nullable
  public static <T extends IValidationSource> IValidationExecutorSet <T> getAsVES (@NonNull final IValidationExecutorSetRegistry <T> aRegistry,
                                                                                   @Nullable final IJsonObject aJson)
  {
    return PhiveResultRestorer.getAsVES (aRegistry, PhiveJsonCodec.read (aJson));
  }

  /**
   * Read the validation results, resolving only the validation types of
   * {@link com.helger.phive.api.EValidationType}.
   *
   * @param aJson
   *        The JSON to read. May be <code>null</code>.
   * @return <code>null</code> if the JSON is <code>null</code> or invalid.
   */
  @Nullable
  public static ValidationResultList getAsValidationResultList (@Nullable final IJsonObject aJson)
  {
    final PhiveResult aResult = PhiveJsonCodec.read (aJson);
    return aResult == null ? null : PhiveResultRestorer.getAsValidationResultList (aResult);
  }

  /**
   * Read the validation results.
   *
   * @param aJson
   *        The JSON to read. May be <code>null</code>.
   * @param aValidationTypeResolver
   *        The resolver from the validation type ID to the validation type. May not be
   *        <code>null</code>.
   * @param aValidationSourceRestorer
   *        The restorer for the validation source. May not be <code>null</code>.
   * @return <code>null</code> if the JSON is <code>null</code> or invalid.
   */
  @Nullable
  public static ValidationResultList getAsValidationResultList (@Nullable final IJsonObject aJson,
                                                                @NonNull final Function <String, IValidationType> aValidationTypeResolver,
                                                                @NonNull final IValidationSourceRestorer aValidationSourceRestorer)
  {
    final PhiveResult aResult = PhiveJsonCodec.read (aJson);
    return aResult == null ? null
                           : PhiveResultRestorer.getAsValidationResultList (aResult,
                                                                            aValidationTypeResolver,
                                                                            aValidationSourceRestorer);
  }
}
