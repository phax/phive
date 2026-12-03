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

import java.time.Duration;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.hashcode.HashCodeGenerator;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.diagnostics.error.list.IErrorList;
import com.helger.phive.api.artefact.IValidationArtefact;
import com.helger.phive.api.execute.ValidationContext;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.source.IValidationSource;
import com.helger.phive.api.validity.EExtendedValidity;

/**
 * Abstract base implementation of {@link IValidationExecutor}.
 *
 * @author Philip Helger
 * @param <SOURCETYPE>
 *        The validation source type to be used.
 */
@Immutable
public abstract class AbstractValidationExecutor <SOURCETYPE extends IValidationSource> implements
                                                 IValidationExecutor <SOURCETYPE>
{
  private final IValidationArtefact m_aValidationArtefact;
  private final boolean m_bStopValidationOnError;

  /**
   * Constructor using the "stop validation on error" default of the validation type.
   *
   * @param aValidationArtefact
   *        The validation artefact. May not be <code>null</code>.
   */
  protected AbstractValidationExecutor (@NonNull final IValidationArtefact aValidationArtefact)
  {
    this (aValidationArtefact,
          ValueEnforcer.notNull (aValidationArtefact, "ValidationArtefact")
                       .getValidationType ()
                       .isStopValidationOnError ());
  }

  /**
   * Constructor
   *
   * @param aValidationArtefact
   *        The validation artefact. May not be <code>null</code>.
   * @param bStopValidationOnError
   *        <code>true</code> to stop the validation if this executor finds an error.
   * @since 13.0.0
   */
  protected AbstractValidationExecutor (@NonNull final IValidationArtefact aValidationArtefact,
                                        final boolean bStopValidationOnError)
  {
    ValueEnforcer.notNull (aValidationArtefact, "ValidationArtefact");

    m_aValidationArtefact = aValidationArtefact;
    m_bStopValidationOnError = bStopValidationOnError;
  }

  @NonNull
  public final IValidationArtefact getValidationArtefact ()
  {
    return m_aValidationArtefact;
  }

  public final boolean isStopValidationOnError ()
  {
    return m_bStopValidationOnError;
  }

  /**
   * Create the result of an executed validation layer. The validity is determined with the validity
   * determinator of the context.
   *
   * @param aErrorList
   *        The errors found. May not be <code>null</code>.
   * @param aContext
   *        The validation context. May not be <code>null</code>.
   * @param aDuration
   *        The duration of the validation. May not be <code>null</code>.
   * @return The new result. Never <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  protected final ValidationResult createValidationResult (@NonNull final IErrorList aErrorList,
                                                           @NonNull final ValidationContext aContext,
                                                           @NonNull final Duration aDuration)
  {
    final EExtendedValidity eValidity = aContext.validityDeterminator ().getValidity (this, aErrorList);
    return new ValidationResult (m_aValidationArtefact, aErrorList, eValidity, aDuration);
  }

  @Override
  public boolean equals (final Object o)
  {
    if (o == this)
      return true;
    if (o == null || !getClass ().equals (o.getClass ()))
      return false;
    final AbstractValidationExecutor <?> rhs = (AbstractValidationExecutor <?>) o;
    return m_aValidationArtefact.equals (rhs.m_aValidationArtefact) &&
           m_bStopValidationOnError == rhs.m_bStopValidationOnError;
  }

  @Override
  public int hashCode ()
  {
    return new HashCodeGenerator (this).append (m_aValidationArtefact).append (m_bStopValidationOnError).getHashCode ();
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (this).append ("ValidationArtefact", m_aValidationArtefact)
                                       .append ("StopValidationOnError", m_bStopValidationOnError)
                                       .getToString ();
  }
}
