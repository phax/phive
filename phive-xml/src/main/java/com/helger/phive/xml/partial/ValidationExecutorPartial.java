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
package com.helger.phive.xml.partial;

import java.util.Locale;
import javax.xml.xpath.XPathExpressionException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.equals.EqualsHelper;
import com.helger.base.hashcode.HashCodeGenerator;
import com.helger.base.timing.StopWatch;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.phive.api.executor.AbstractValidationExecutor;
import com.helger.phive.api.executor.IValidationExecutor;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.validity.IValidityDeterminator;
import com.helger.phive.xml.prerequisite.XPathPrerequisite;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;

/**
 * A generic validation executor that applies another (wrapped) executor not on the source document
 * itself, but on parts of it. The parts are selected via the XPath expression of a
 * {@link PartialContext} and each matching node is passed as a partial source (see
 * {@link ValidationSourceXML#createPartial(String, org.w3c.dom.Node)}) to the wrapped executor.
 * Partial sources are converted into a standalone document before XSLT based validation, so that
 * Schematron rules with absolute contexts (like <code>/ubl:Invoice</code>) work on the selected
 * part as if it was the document root.
 * <p>
 * Typical use case: validate the business document contained in an envelope (like the SBDH) with
 * the existing XML Schema and Schematron executors of that business document.
 * <p>
 * Optionally an {@link XPathPrerequisite} can be provided, that is evaluated against the document
 * this executor is applied on. If it is not fulfilled, the validation layer is not applicable.
 * <p>
 * The validation artefact and by default the "stop validation on error" setting are taken from the
 * wrapped executor, so that the validation results look like the ones of the wrapped executor.
 * <p>
 * Instances of this class are immutable and can be used from multiple threads at the same time.
 *
 * @author Philip Helger
 * @since 12.3.0
 */
@Immutable
public class ValidationExecutorPartial extends AbstractValidationExecutor <IValidationSourceXML>
{
  private final IValidationExecutor <IValidationSourceXML> m_aWrappedExecutor;
  private final PartialContext m_aPartialContext;
  private final XPathPrerequisite m_aPrerequisite;

  /**
   * Constructor using the "stop validation on error" setting of the wrapped executor.
   *
   * @param aWrappedExecutor
   *        The executor to be applied on each matching part. May not be <code>null</code>.
   * @param aPartialContext
   *        The partial context that defines the rules for finding the parts to validate. May not be
   *        <code>null</code>.
   * @param aPrerequisite
   *        The optional prerequisite that must be fulfilled for the validation to be performed. May
   *        be <code>null</code>.
   * @since 13.0.0
   */
  public ValidationExecutorPartial (@NonNull final IValidationExecutor <IValidationSourceXML> aWrappedExecutor,
                                    @NonNull final PartialContext aPartialContext,
                                    @Nullable final XPathPrerequisite aPrerequisite)
  {
    this (aWrappedExecutor,
          aPartialContext,
          aPrerequisite,
          ValueEnforcer.notNull (aWrappedExecutor, "WrappedExecutor").isStopValidationOnError ());
  }

  /**
   * Constructor
   *
   * @param aWrappedExecutor
   *        The executor to be applied on each matching part. May not be <code>null</code>.
   * @param aPartialContext
   *        The partial context that defines the rules for finding the parts to validate. May not be
   *        <code>null</code>.
   * @param aPrerequisite
   *        The optional prerequisite that must be fulfilled for the validation to be performed. May
   *        be <code>null</code>.
   * @param bStopValidationOnError
   *        <code>true</code> to stop the validation if this executor finds an error.
   * @since 13.0.0
   */
  public ValidationExecutorPartial (@NonNull final IValidationExecutor <IValidationSourceXML> aWrappedExecutor,
                                    @NonNull final PartialContext aPartialContext,
                                    @Nullable final XPathPrerequisite aPrerequisite,
                                    final boolean bStopValidationOnError)
  {
    super (ValueEnforcer.notNull (aWrappedExecutor, "WrappedExecutor").getValidationArtefact (),
           bStopValidationOnError);
    ValueEnforcer.notNull (aPartialContext, "PartialContext");

    m_aWrappedExecutor = aWrappedExecutor;
    m_aPartialContext = aPartialContext;
    m_aPrerequisite = aPrerequisite;
  }

  /**
   * @return The executor applied on each matching part. Never <code>null</code>.
   */
  @NonNull
  public final IValidationExecutor <IValidationSourceXML> getWrappedExecutor ()
  {
    return m_aWrappedExecutor;
  }

  /**
   * @return The partial context used to select the parts. Never <code>null</code>.
   * @since 13.0.0 (was <code>getContext</code>)
   */
  @NonNull
  public final PartialContext getPartialContext ()
  {
    return m_aPartialContext;
  }

  /**
   * @return The optional prerequisite. May be <code>null</code>.
   * @since 13.0.0
   */
  @Nullable
  public final XPathPrerequisite getPrerequisite ()
  {
    return m_aPrerequisite;
  }

  /**
   * Get a variant of this executor that applies a different wrapped executor.
   *
   * @param aWrappedExecutor
   *        The new wrapped executor. May not be <code>null</code>.
   * @return This object if the wrapped executor is unchanged, a new executor otherwise. Never
   *         <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  public ValidationExecutorPartial getWithWrappedExecutor (@NonNull final IValidationExecutor <IValidationSourceXML> aWrappedExecutor)
  {
    if (aWrappedExecutor == m_aWrappedExecutor)
      return this;
    return new ValidationExecutorPartial (aWrappedExecutor,
                                          m_aPartialContext,
                                          m_aPrerequisite,
                                          isStopValidationOnError ());
  }

  @NonNull
  public ValidationExecutorPartial getWithStopValidationOnError (final boolean bStopValidationOnError)
  {
    if (bStopValidationOnError == isStopValidationOnError ())
      return this;
    return new ValidationExecutorPartial (m_aWrappedExecutor,
                                          m_aPartialContext,
                                          m_aPrerequisite,
                                          bStopValidationOnError);
  }

  @NonNull
  private ValidationResult _createErrorResult (@NonNull final String sErrorText,
                                               @NonNull final Exception ex,
                                               @NonNull final IValidityDeterminator <IValidationSourceXML> aValidityDeterminator,
                                               @NonNull final StopWatch aSW)
  {
    final ErrorList aErrorList = new ErrorList (SingleError.builderError ()
                                                           .errorLocation (getValidationArtefact ().getRuleResourcePath ())
                                                           .errorText (sErrorText)
                                                           .linkedException (ex)
                                                           .build ());
    return createValidationResult (aErrorList,
                                   aValidityDeterminator.getValidity (this, aErrorList),
                                   aSW.stopAndGetDuration ());
  }

  @NonNull
  public ValidationResult applyValidation (@NonNull final IValidationSourceXML aSource,
                                           @NonNull final IValidityDeterminator <IValidationSourceXML> aValidityDeterminator,
                                           @Nullable final Locale aLocale)
  {
    ValueEnforcer.notNull (aSource, "Source");

    final StopWatch aSW = StopWatch.createdStarted ();
    final Node aSourceNode = aSource.getNode ();

    if (m_aPrerequisite != null)
    {
      try
      {
        if (!m_aPrerequisite.isFulfilled (aSourceNode))
        {
          // Prerequisite not fulfilled - nothing to validate
          return ValidationResult.createNotApplicableResult (getValidationArtefact (), aSW.stopAndGetDuration ());
        }
      }
      catch (final XPathExpressionException ex)
      {
        return _createErrorResult ("Failed to evaluate the prerequisite XPath expression '" +
                                   m_aPrerequisite.getXPath () +
                                   "'",
                                   ex,
                                   aValidityDeterminator,
                                   aSW);
      }
    }

    final NodeList aNodeSet;
    try
    {
      aNodeSet = m_aPartialContext.evaluateNodeSet (aSourceNode);
    }
    catch (final XPathExpressionException ex)
    {
      return _createErrorResult ("Failed to evaluate the partial XPath expression '" +
                                 m_aPartialContext.getXPath () +
                                 "'",
                                 ex,
                                 aValidityDeterminator,
                                 aSW);
    }

    final ErrorList aErrorList = new ErrorList ();
    final int nMatchingNodes = aNodeSet.getLength ();

    if (m_aPartialContext.hasMinNodeCount ())
      if (nMatchingNodes < m_aPartialContext.getMinNodeCount ())
      {
        // Too little matches found
        aErrorList.add (SingleError.builderFatalError ()
                                   .errorLocation (getValidationArtefact ().getRuleResourcePath ())
                                   .errorText ("The minimum number of result nodes (" +
                                               m_aPartialContext.getMinNodeCount () +
                                               ") is not met")
                                   .build ());
      }
    if (m_aPartialContext.hasMaxNodeCount ())
      if (nMatchingNodes > m_aPartialContext.getMaxNodeCount ())
      {
        // Too many matches found
        aErrorList.add (SingleError.builderFatalError ()
                                   .errorLocation (getValidationArtefact ().getRuleResourcePath ())
                                   .errorText ("The maximum number of result nodes (" +
                                               m_aPartialContext.getMaxNodeCount () +
                                               ") is not met")
                                   .build ());
      }

    for (int i = 0; i < nMatchingNodes; ++i)
    {
      // Apply the wrapped executor on each part separately
      final IValidationSourceXML aPartialSource = ValidationSourceXML.createPartial (aSource.getSystemID (),
                                                                                     aNodeSet.item (i));
      final ValidationResult aPartialResult = m_aWrappedExecutor.applyValidation (aPartialSource,
                                                                                  aValidityDeterminator,
                                                                                  aLocale);
      aErrorList.addAll (aPartialResult.getErrorList ());
    }

    // Build result object
    return createValidationResult (aErrorList,
                                   aValidityDeterminator.getValidity (this, aErrorList),
                                   aSW.stopAndGetDuration ());
  }

  @Override
  public boolean equals (final Object o)
  {
    if (o == this)
      return true;
    if (!super.equals (o))
      return false;
    final ValidationExecutorPartial rhs = (ValidationExecutorPartial) o;
    return m_aWrappedExecutor.equals (rhs.m_aWrappedExecutor) &&
           m_aPartialContext.equals (rhs.m_aPartialContext) &&
           EqualsHelper.equals (m_aPrerequisite, rhs.m_aPrerequisite);
  }

  @Override
  public int hashCode ()
  {
    return HashCodeGenerator.getDerived (super.hashCode ())
                            .append (m_aWrappedExecutor)
                            .append (m_aPartialContext)
                            .append (m_aPrerequisite)
                            .getHashCode ();
  }

  @Override
  public String toString ()
  {
    return ToStringGenerator.getDerived (super.toString ())
                            .append ("WrappedExecutor", m_aWrappedExecutor)
                            .append ("PartialContext", m_aPartialContext)
                            .appendIfNotNull ("Prerequisite", m_aPrerequisite)
                            .getToString ();
  }

  /**
   * Create a new instance without a prerequisite.
   *
   * @param aWrappedExecutor
   *        The executor to be applied on each matching part. May not be <code>null</code>.
   * @param aPartialContext
   *        The partial context that defines the rules for finding the parts to validate. May not be
   *        <code>null</code>.
   * @return The new executor and never <code>null</code>.
   */
  @NonNull
  public static ValidationExecutorPartial create (@NonNull final IValidationExecutor <IValidationSourceXML> aWrappedExecutor,
                                                  @NonNull final PartialContext aPartialContext)
  {
    return new ValidationExecutorPartial (aWrappedExecutor, aPartialContext, null);
  }
}
