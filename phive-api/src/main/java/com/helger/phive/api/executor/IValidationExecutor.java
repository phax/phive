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
package com.helger.phive.api.executor;

import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.style.MustImplementEqualsAndHashcode;
import com.helger.phive.api.artefact.IValidationArtefact;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.source.IValidationSource;
import com.helger.phive.api.validity.IValidityDeterminator;

/**
 * Base interface for performing validation of a single document based on the rules of a single
 * validation artefact. Since 13.0.0 all implementations must be immutable, so that an executor can
 * be shared between validation executor sets and used from multiple threads at the same time.
 * Variants of an executor are created with the <code>getWith...</code> methods.
 *
 * @author Philip Helger
 * @param <SOURCETYPE>
 *        The validation source type to be used.
 */
@MustImplementEqualsAndHashcode
public interface IValidationExecutor <SOURCETYPE extends IValidationSource>
{
  /**
   * @return The validation artefact used to validate the document. Never <code>null</code>.
   */
  @NonNull
  IValidationArtefact getValidationArtefact ();

  /**
   * @return <code>true</code> if a negative validation stops further validations.
   * @since 5.3.1; previously on validation type level only
   */
  boolean isStopValidationOnError ();

  /**
   * Get a variant of this executor with a different "stop validation on error" flag.
   *
   * @param bStopValidationOnError
   *        <code>true</code> to stop the validation if this executor finds an error,
   *        <code>false</code> to continue.
   * @return This object if the flag is unchanged, a new executor otherwise. Never
   *         <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  IValidationExecutor <SOURCETYPE> getWithStopValidationOnError (boolean bStopValidationOnError);

  /**
   * Perform validation of the provided source.
   *
   * @param aSource
   *        Source to be validated. May not be <code>null</code>.
   * @param aValidityDeterminator
   *        The validity determinator to be used. May not be <code>null</code>. Since 12.0.0
   * @param aLocale
   *        The locale to use for error messages if applicable. May be <code>null</code> in which
   *        case the system default locale is used.
   * @return Never <code>null</code>.
   */
  @NonNull
  ValidationResult applyValidation (@NonNull SOURCETYPE aSource,
                                    @NonNull IValidityDeterminator <SOURCETYPE> aValidityDeterminator,
                                    @Nullable Locale aLocale);
}
