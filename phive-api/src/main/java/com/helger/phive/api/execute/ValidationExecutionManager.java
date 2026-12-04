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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.state.EValidity;
import com.helger.base.timing.StopWatch;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.phive.api.executor.IValidationExecutor;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.source.IValidationSource;

/**
 * Execute multiple {@link IValidationExecutor}s at once. It is basically a chain of validators with
 * different syntaxes (XSD, Schematron) and different rules (rule files). All validation executors
 * are handled in the order they are specified.
 * <p>
 * Since 13.0.0 this class is immutable and can be reused for multiple validations, also from
 * multiple threads at the same time. The settings of a validation run are passed as
 * {@link ValidationContext}.
 *
 * @author Philip Helger
 * @param <SOURCETYPE>
 *        The validation source type to be used.
 */
@Immutable
public class ValidationExecutionManager <SOURCETYPE extends IValidationSource> implements
                                        IValidationExecutionManager <SOURCETYPE>
{
  private static final Logger LOGGER = LoggerFactory.getLogger (ValidationExecutionManager.class);

  private final ICommonsList <IValidationExecutor <SOURCETYPE>> m_aExecutors;

  /**
   * Constructor
   *
   * @param aExecutors
   *        The executors to be used. May not be <code>null</code> and may not contain
   *        <code>null</code> values. A copy is stored.
   * @since 13.0.0
   */
  public ValidationExecutionManager (@NonNull final Iterable <? extends IValidationExecutor <SOURCETYPE>> aExecutors)
  {
    ValueEnforcer.notNull (aExecutors, "Executors");
    m_aExecutors = new CommonsArrayList <> (aExecutors);
    ValueEnforcer.noNullValue (m_aExecutors, "Executors");
  }

  /**
   * @return The number contained executors. Always &ge; 0.
   */
  @Nonnegative
  public final int getExecutorCount ()
  {
    return m_aExecutors.size ();
  }

  /**
   * @return A copy of the list of the contained executors. Never <code>null</code>.
   */
  @NonNull
  @ReturnsMutableCopy
  public final ICommonsList <IValidationExecutor <SOURCETYPE>> getAllExecutors ()
  {
    return m_aExecutors.getClone ();
  }

  public void executeValidation (@NonNull final SOURCETYPE aSource,
                                 @NonNull final ValidationResultList aValidationResults,
                                 @NonNull final ValidationContext aContext)
  {
    ValueEnforcer.notNull (aSource, "Source");
    ValueEnforcer.notNull (aValidationResults, "ValidationResults");
    ValueEnforcer.notNull (aContext, "Context");

    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Executing validation on source " + aSource + " with " + aContext);

    final StopWatch aSW = StopWatch.createdStarted ();
    boolean bSkipRest = false;

    // Run over all executors
    for (final IValidationExecutor <SOURCETYPE> aExecutor : m_aExecutors)
    {
      if (bSkipRest)
      {
        // Ignore executor because of previous failures
        aValidationResults.add (ValidationResult.createSkippedResult (aExecutor.getValidationArtefact ()));
      }
      else
      {
        // Execute validation - the validity is determined by the executor via the context
        final ValidationResult aResult = aExecutor.applyValidation (aSource, aContext);
        aValidationResults.add (aResult);

        if (aResult.getValidity ().isInvalid () && aExecutor.isStopValidationOnError ())
        {
          // Ignore all following executors
          bSkipRest = true;
        }
      }
    }

    aSW.stop ();
    aValidationResults.setValidationDuration (aSW.getDuration ());
  }

  @NonNull
  public EValidity executeFastValidation (@NonNull final SOURCETYPE aSource, @NonNull final ValidationContext aContext)
  {
    ValueEnforcer.notNull (aSource, "Source");
    ValueEnforcer.notNull (aContext, "Context");

    for (final IValidationExecutor <SOURCETYPE> aExecutor : m_aExecutors)
    {
      final ValidationResult aResult = aExecutor.applyValidation (aSource, aContext);
      if (aResult.getValidity ().isInvalid ())
      {
        // Break asap
        return EValidity.INVALID;
      }
    }

    // Absence of invalidity means (currently) valid
    return EValidity.VALID;
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("Executors", m_aExecutors).getToString ();
  }

  /**
   * Shortcut method to perform the full validation of a VES onto a specific object to be validated,
   * using the default validation context.
   *
   * @param aVES
   *        The VES to be used. May not be <code>null</code>.
   * @param aSource
   *        The object to be validated. May not be <code>null</code>.
   * @return The validation result list and never <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  public static <ST extends IValidationSource> ValidationResultList executeValidation (@NonNull final IValidationExecutorSet <ST> aVES,
                                                                                       @NonNull final ST aSource)
  {
    return new ValidationExecutionManager <> (aVES).executeValidation (aSource);
  }

  /**
   * Shortcut method to perform the full validation of a VES onto a specific object to be validated.
   *
   * @param aVES
   *        The VES to be used. May not be <code>null</code>.
   * @param aSource
   *        The object to be validated. May not be <code>null</code>.
   * @param aContext
   *        The context of the validation run. May not be <code>null</code>.
   * @return The validation result list and never <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  public static <ST extends IValidationSource> ValidationResultList executeValidation (@NonNull final IValidationExecutorSet <ST> aVES,
                                                                                       @NonNull final ST aSource,
                                                                                       @NonNull final ValidationContext aContext)
  {
    return new ValidationExecutionManager <> (aVES).executeValidation (aSource, aContext);
  }

  /**
   * Shortcut method to perform the full validation of a VES onto a specific object to be validated.
   *
   * @param aVES
   *        The VES to be used. May not be <code>null</code>.
   * @param aSource
   *        The object to be validated. May not be <code>null</code>.
   * @param aValidationResults
   *        The result list to be filled. May not be <code>null</code>. Note: this list is NOT
   *        altered before start. For each contained executor a result is added to the result list.
   * @param aContext
   *        The context of the validation run. May not be <code>null</code>.
   * @since 13.0.0
   */
  public static <ST extends IValidationSource> void executeValidation (@NonNull final IValidationExecutorSet <ST> aVES,
                                                                       @NonNull final ST aSource,
                                                                       @NonNull final ValidationResultList aValidationResults,
                                                                       @NonNull final ValidationContext aContext)
  {
    new ValidationExecutionManager <> (aVES).executeValidation (aSource, aValidationResults, aContext);
  }

  /**
   * Shortcut method to perform the fast validation of a VES onto a specific object to be validated.
   *
   * @param aVES
   *        The VES to be used. May not be <code>null</code>.
   * @param aSource
   *        The object to be validated. May not be <code>null</code>.
   * @param aContext
   *        The context of the validation run. May not be <code>null</code>.
   * @return The validity of the validated object and never <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  public static <ST extends IValidationSource> EValidity executeFastValidation (@NonNull final IValidationExecutorSet <ST> aVES,
                                                                                @NonNull final ST aSource,
                                                                                @NonNull final ValidationContext aContext)
  {
    return new ValidationExecutionManager <> (aVES).executeFastValidation (aSource, aContext);
  }
}
