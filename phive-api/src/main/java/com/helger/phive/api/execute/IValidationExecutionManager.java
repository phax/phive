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
package com.helger.phive.api.execute;

import org.jspecify.annotations.NonNull;

import com.helger.base.state.EValidity;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.source.IValidationSource;

/**
 * Interface for an execution manager that applies a set of rules onto an object to be validated
 * (validation source).
 *
 * @author Philip Helger
 * @param <SOURCETYPE>
 *        The validation source type to be used.
 */
public interface IValidationExecutionManager <SOURCETYPE extends IValidationSource>
{
  /**
   * Perform a validation with all the contained executors and the default validation context.
   *
   * @param aSource
   *        The source artefact to be validated. May not be <code>null</code>.
   * @return The validation result list. Never <code>null</code>. For each contained executor a
   *         result is added to the result list.
   * @see ValidationContext#createDefault()
   */
  @NonNull
  default ValidationResultList executeValidation (@NonNull final SOURCETYPE aSource)
  {
    return executeValidation (aSource, ValidationContext.createDefault ());
  }

  /**
   * Perform a validation with all the contained executors.
   *
   * @param aSource
   *        The source artefact to be validated. May not be <code>null</code>.
   * @param aContext
   *        The context of the validation run. May not be <code>null</code>.
   * @return The validation result list. Never <code>null</code>. For each contained executor a
   *         result is added to the result list.
   * @since 13.0.0
   */
  @NonNull
  default ValidationResultList executeValidation (@NonNull final SOURCETYPE aSource,
                                                  @NonNull final ValidationContext aContext)
  {
    final ValidationResultList ret = new ValidationResultList (aSource);
    executeValidation (aSource, ret, aContext);
    return ret;
  }

  /**
   * Perform a validation with all the contained executors.
   *
   * @param aSource
   *        The source artefact to be validated. May not be <code>null</code>.
   * @param aValidationResults
   *        The result list to be filled. May not be <code>null</code>. Note: this list is NOT
   *        altered before start. For each contained executor a result is added to the result list.
   * @param aContext
   *        The context of the validation run. May not be <code>null</code>.
   * @since 13.0.0
   */
  void executeValidation (@NonNull SOURCETYPE aSource,
                          @NonNull ValidationResultList aValidationResults,
                          @NonNull ValidationContext aContext);

  /**
   * Perform a fast validation that stops on the first invalid validation layer, using the default
   * validation context.
   *
   * @param aSource
   *        The source artefact to be validated. May not be <code>null</code>.
   * @return {@link EValidity#VALID} if the document is valid, {@link EValidity#INVALID} if the
   *         document is invalid. Never <code>null</code>.
   */
  @NonNull
  default EValidity executeFastValidation (@NonNull final SOURCETYPE aSource)
  {
    return executeFastValidation (aSource, ValidationContext.createDefault ());
  }

  /**
   * Perform a fast validation that stops on the first invalid validation layer.
   *
   * @param aSource
   *        The source artefact to be validated. May not be <code>null</code>.
   * @param aContext
   *        The context of the validation run. May not be <code>null</code>.
   * @return {@link EValidity#VALID} if no validation layer is invalid, {@link EValidity#INVALID}
   *         otherwise. Never <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  EValidity executeFastValidation (@NonNull SOURCETYPE aSource, @NonNull ValidationContext aContext);
}
