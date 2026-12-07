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
package com.helger.phive.result.xml;

import java.util.Locale;
import java.util.function.Function;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.diagnostics.error.IError;
import com.helger.phive.api.IValidationType;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.executorset.IValidationExecutorSetRegistry;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.source.IValidationSource;
import com.helger.phive.result.CPhiveResult;
import com.helger.phive.result.IValidationSourceRestorer;
import com.helger.phive.result.PhiveResultCreator;
import com.helger.phive.result.PhiveResultRestorer;
import com.helger.phive.result.model.PhiveResult;
import com.helger.xml.microdom.IMicroElement;

/**
 * A utility class to create a common XML representation of a PHIVE result and to read it back. This
 * is a facade on {@link PhiveResultCreator}, {@link PhiveXMLCodec} and {@link PhiveResultRestorer}
 * - use them directly for more control (e.g. to contain the content of the validation source or the
 * metadata of the source document).
 *
 * @author Philip Helger
 * @since 10.0.3
 */
@Immutable
public final class PhiveXMLHelper
{
  private PhiveXMLHelper ()
  {}

  /**
   * Get the XML representation of a single error.
   *
   * @param aError
   *        The error to convert. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The locale to resolve the error text. May not be <code>null</code>.
   * @return The XML representation. Never <code>null</code>.
   */
  @NonNull
  public static IMicroElement getXMLError (@NonNull final IError aError, @NonNull final Locale aDisplayLocale)
  {
    return PhiveXMLCodec.getAsXML (PhiveResultCreator.createItem (aError, aDisplayLocale), CPhiveResult.XML_ITEM);
  }

  /**
   * Get the XML representation of a VES.
   *
   * @param aVES
   *        The VES to convert. May not be <code>null</code>.
   * @return The XML representation. Never <code>null</code>.
   */
  @NonNull
  public static IMicroElement getXMLVES (@NonNull final IValidationExecutorSet <?> aVES)
  {
    return PhiveXMLCodec.getAsXML (PhiveResultCreator.createVES (aVES), CPhiveResult.VES);
  }

  /**
   * Add a global error to the response, that occurred before the validation itself.
   *
   * @param aResponse
   *        The response XML to add to. May not be <code>null</code>.
   * @param sErrorMsg
   *        The error message. May not be <code>null</code>.
   * @param nDurationMilliseconds
   *        The duration until the error occurred. Must be &ge; 0.
   */
  public static void applyGlobalError (@NonNull final IMicroElement aResponse,
                                       @NonNull final String sErrorMsg,
                                       @Nonnegative final long nDurationMilliseconds)
  {
    ValueEnforcer.notNull (aResponse, "Response");
    PhiveXMLCodec.applyTo (aResponse, PhiveResultCreator.createGlobalError (sErrorMsg, nDurationMilliseconds));
  }

  /**
   * Add the validation results to the response. The validation source is described without its
   * content.
   *
   * @param aResponse
   *        The response XML to add to. May not be <code>null</code>.
   * @param aVES
   *        The VES that was used to validate. May be <code>null</code>.
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The display locale to be used. May not be <code>null</code>.
   */
  public static void applyValidationResultList (@NonNull final IMicroElement aResponse,
                                                @Nullable final IValidationExecutorSet <?> aVES,
                                                @NonNull final ValidationResultList aValidationResultList,
                                                @NonNull final Locale aDisplayLocale)
  {
    ValueEnforcer.notNull (aResponse, "Response");
    PhiveXMLCodec.applyTo (aResponse,
                           new PhiveResultCreator ().ves (aVES).create (aValidationResultList, aDisplayLocale));
  }

  /**
   * Add a global error to the response, that occurred before the validation itself, in the layout
   * of format version 1.0 (as created before v13.0.0, all elements in no namespace).
   *
   * @param aResponse
   *        The response XML to add to. May not be <code>null</code>.
   * @param sErrorMsg
   *        The error message. May not be <code>null</code>.
   * @param nDurationMilliseconds
   *        The duration until the error occurred. Must be &ge; 0.
   * @since 13.0.2
   * @see PhiveXMLCodecV1
   */
  public static void applyGlobalErrorV1 (@NonNull final IMicroElement aResponse,
                                         @NonNull final String sErrorMsg,
                                         @Nonnegative final long nDurationMilliseconds)
  {
    ValueEnforcer.notNull (aResponse, "Response");
    PhiveXMLCodecV1.applyTo (aResponse, PhiveResultCreator.createGlobalError (sErrorMsg, nDurationMilliseconds));
  }

  /**
   * Add the validation results to the response in the layout of format version 1.0 (as created
   * before v13.0.0, all elements in no namespace). The validation source is described without its
   * content.
   *
   * @param aResponse
   *        The response XML to add to. May not be <code>null</code>.
   * @param aVES
   *        The VES that was used to validate. May be <code>null</code>.
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The display locale to be used. May not be <code>null</code>.
   * @since 13.0.2
   * @see PhiveXMLCodecV1
   */
  public static void applyValidationResultListV1 (@NonNull final IMicroElement aResponse,
                                                  @Nullable final IValidationExecutorSet <?> aVES,
                                                  @NonNull final ValidationResultList aValidationResultList,
                                                  @NonNull final Locale aDisplayLocale)
  {
    ValueEnforcer.notNull (aResponse, "Response");
    PhiveXMLCodecV1.applyTo (aResponse,
                             new PhiveResultCreator ().ves (aVES).create (aValidationResultList, aDisplayLocale));
  }

  /**
   * Create a complete XML element with the validation results, that is valid according to the XML
   * Schema {@link CPhiveResult#XSD_PATH}.
   *
   * @param aVES
   *        The VES that was used to validate. May be <code>null</code>.
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   * @param aDisplayLocale
   *        The display locale to be used. May not be <code>null</code>.
   * @return The new element named {@link CPhiveResult#XML_ROOT_ELEMENT}. Never <code>null</code>.
   */
  @NonNull
  public static IMicroElement getAsXML (@Nullable final IValidationExecutorSet <?> aVES,
                                        @NonNull final ValidationResultList aValidationResultList,
                                        @NonNull final Locale aDisplayLocale)
  {
    return PhiveXMLCodec.getAsXML (new PhiveResultCreator ().ves (aVES).create (aValidationResultList, aDisplayLocale));
  }

  /**
   * Read a single error.
   *
   * @param aObj
   *        The XML to read. May not be <code>null</code>.
   * @return The error. Never <code>null</code>.
   */
  @NonNull
  public static IError getAsIError (@NonNull final IMicroElement aObj)
  {
    return PhiveResultRestorer.getAsError (PhiveXMLCodec.readItem (aObj));
  }

  /**
   * Get the VES of the result from the registry.
   *
   * @param <T>
   *        The validation source type
   * @param aRegistry
   *        The registry to look up the VES. May not be <code>null</code>.
   * @param aElement
   *        The XML of the complete result. May be <code>null</code>.
   * @return <code>null</code> if the result contains no VES or if it is not registered.
   */
  @Nullable
  public static <T extends IValidationSource> IValidationExecutorSet <T> getAsVES (@NonNull final IValidationExecutorSetRegistry <T> aRegistry,
                                                                                   @Nullable final IMicroElement aElement)
  {
    return PhiveResultRestorer.getAsVES (aRegistry, PhiveXMLCodec.read (aElement));
  }

  /**
   * Read the validation results, resolving only the validation types of
   * {@link com.helger.phive.api.EValidationType}.
   *
   * @param aElement
   *        The XML to read. May be <code>null</code>.
   * @return <code>null</code> if the XML is <code>null</code> or invalid.
   */
  @Nullable
  public static ValidationResultList getAsValidationResultList (@Nullable final IMicroElement aElement)
  {
    final PhiveResult aResult = PhiveXMLCodec.read (aElement);
    return aResult == null ? null : PhiveResultRestorer.getAsValidationResultList (aResult);
  }

  /**
   * Read the validation results.
   *
   * @param aElement
   *        The XML to read. May be <code>null</code>.
   * @param aValidationTypeResolver
   *        The resolver from the validation type ID to the validation type. May not be
   *        <code>null</code>.
   * @param aValidationSourceRestorer
   *        The restorer for the validation source. May not be <code>null</code>.
   * @return <code>null</code> if the XML is <code>null</code> or invalid.
   */
  @Nullable
  public static ValidationResultList getAsValidationResultList (@Nullable final IMicroElement aElement,
                                                                @NonNull final Function <String, IValidationType> aValidationTypeResolver,
                                                                @NonNull final IValidationSourceRestorer aValidationSourceRestorer)
  {
    final PhiveResult aResult = PhiveXMLCodec.read (aElement);
    return aResult == null ? null
                           : PhiveResultRestorer.getAsValidationResultList (aResult,
                                                                            aValidationTypeResolver,
                                                                            aValidationSourceRestorer);
  }
}
