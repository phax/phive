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
package com.helger.phive.api.result;

import java.time.Duration;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.style.ReturnsMutableObject;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diagnostics.error.list.IErrorList;
import com.helger.phive.api.artefact.IValidationArtefact;
import com.helger.phive.api.validity.EExtendedValidity;

/**
 * This record captures the validation result of a single validation layer. It contains the
 * validation artefact, the errors occurred, the validity and the duration. Since 13.0.0 it is a
 * record; the getters are kept.
 *
 * @param validationArtefact
 *        The validation artefact that was applied. May not be <code>null</code>.
 * @param errorList
 *        The list of errors applying the validation artefact. May not be <code>null</code>.
 * @param validity
 *        The validity determined by a validity determinator. May not be <code>null</code>.
 * @param duration
 *        The duration it took to get the validation results. May not be <code>null</code>.
 * @author Philip Helger
 */
@NotThreadSafe
public record ValidationResult (@NonNull IValidationArtefact validationArtefact,
                                @NonNull IErrorList errorList,
                                @NonNull EExtendedValidity validity,
                                @NonNull Duration duration)
{
  public ValidationResult
  {
    ValueEnforcer.notNull (validationArtefact, "ValidationArtefact");
    ValueEnforcer.notNull (errorList, "ErrorList");
    ValueEnforcer.notNull (validity, "Validity");
    ValueEnforcer.notNull (duration, "Duration");
  }

  /**
   * @return The validation artefact that was applied. Never <code>null</code>.
   */
  @NonNull
  public IValidationArtefact getValidationArtefact ()
  {
    return validationArtefact;
  }

  /**
   * @return The errors of the validation layer. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableObject
  public IErrorList getErrorList ()
  {
    return errorList;
  }

  /**
   * @return The validity of the validation layer. Never <code>null</code>.
   */
  @NonNull
  public EExtendedValidity getValidity ()
  {
    return validity;
  }

  /**
   * @return The duration of the validation layer. Never <code>null</code>.
   */
  @NonNull
  public Duration getDuration ()
  {
    return duration;
  }

  /**
   * @return The duration of the validation layer in milliseconds.
   */
  @Nonnegative
  public long getDurationMS ()
  {
    return duration.toMillis ();
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (null).append ("ValidationArtefact", validationArtefact)
                                       .append ("ErrorList", errorList)
                                       .append ("Validity", validity)
                                       .append ("Duration", duration)
                                       .getToString ();
  }

  /**
   * Create an instance for a result that was skipped, because a previous validation layer failed.
   * Use {@link #createNotApplicableResult(IValidationArtefact, Duration)} for a layer that does not
   * apply to the document.
   *
   * @param aValidationArtefact
   *        The validation artefact that was skipped.
   * @return Never <code>null</code>.
   */
  @NonNull
  public static ValidationResult createSkippedResult (@NonNull final IValidationArtefact aValidationArtefact)
  {
    return new ValidationResult (aValidationArtefact, new ErrorList (), EExtendedValidity.SKIPPED, Duration.ZERO);
  }

  /**
   * Create a result for a validation layer that does not apply to the document, e.g. because a
   * prerequisite is not fulfilled.
   *
   * @param aValidationArtefact
   *        The validation artefact that was not applied. May not be <code>null</code>.
   * @param aDuration
   *        The duration needed to find out that the layer does not apply. May not be
   *        <code>null</code>.
   * @return The new result with validity {@link EExtendedValidity#NOT_APPLICABLE}. Never
   *         <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  public static ValidationResult createNotApplicableResult (@NonNull final IValidationArtefact aValidationArtefact,
                                                            @NonNull final Duration aDuration)
  {
    return new ValidationResult (aValidationArtefact, new ErrorList (), EExtendedValidity.NOT_APPLICABLE, aDuration);
  }
}
