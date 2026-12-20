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
package com.helger.phive.xml.xsd;

import java.util.List;
import java.util.function.Supplier;

import javax.xml.transform.Source;
import javax.xml.transform.dom.DOMSource;
import javax.xml.validation.Schema;
import javax.xml.xpath.XPathExpressionException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Node;
import org.xml.sax.SAXParseException;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.array.ArrayHelper;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.equals.EqualsHelper;
import com.helger.base.hashcode.HashCodeGenerator;
import com.helger.base.location.SimpleLocation;
import com.helger.base.timing.StopWatch;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.io.resource.IReadableResource;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.artefact.IValidationArtefact;
import com.helger.phive.api.artefact.ValidationArtefact;
import com.helger.phive.api.execute.ValidationContext;
import com.helger.phive.api.executor.AbstractValidationExecutor;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.xml.prerequisite.XPathPrerequisite;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.xml.namespace.IIterableNamespaceContext;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.sax.AbstractSAXErrorHandler;
import com.helger.xml.schema.XMLSchemaCache;
import com.helger.xml.schema.XMLSchemaValidationHelper;

/**
 * Implementation of {@link AbstractValidationExecutor} for XML Schema validation. Instances are
 * immutable.
 *
 * @author Philip Helger
 */
@Immutable
public class ValidationExecutorXSD extends AbstractValidationExecutor <IValidationSourceXML>
{
  private static final Logger LOGGER = LoggerFactory.getLogger (ValidationExecutorXSD.class);

  private final Supplier <? extends Schema> m_aSchemaProvider;
  private final XPathPrerequisite m_aPrerequisite;
  private final MapBasedNamespaceContext m_aNamespaceContext;

  /**
   * Constructor without prerequisite. By default, if an error occurs in an XSD, the validation does
   * not continue with further validation layers.
   *
   * @param aValidationArtefact
   *        The validation artefact. May not be <code>null</code>.
   * @param aSchemaProvider
   *        The provider of the XML Schema. May not be <code>null</code>.
   */
  public ValidationExecutorXSD (@NonNull final IValidationArtefact aValidationArtefact,
                                @NonNull final Supplier <? extends Schema> aSchemaProvider)
  {
    this (aValidationArtefact, aSchemaProvider, null, true, null);
  }

  /**
   * Constructor. The namespace context is taken from the prerequisite.
   *
   * @param aValidationArtefact
   *        The validation artefact. May not be <code>null</code>.
   * @param aSchemaProvider
   *        The provider of the XML Schema. May not be <code>null</code>.
   * @param aPrerequisite
   *        An optional prerequisite. If it is not fulfilled by the document to be validated, the
   *        validation layer is not applicable. May be <code>null</code>.
   * @param bStopValidationOnError
   *        <code>true</code> to stop the validation if this executor finds an error.
   * @since 13.0.0
   * @deprecated Use
   *             {@link #ValidationExecutorXSD(IValidationArtefact, Supplier, XPathPrerequisite, boolean, IIterableNamespaceContext)}
   *             or {@link ValidationExecutorXSDBuilder} instead.
   */
  @Deprecated (forRemoval = true, since = "13.0.1")
  public ValidationExecutorXSD (@NonNull final IValidationArtefact aValidationArtefact,
                                @NonNull final Supplier <? extends Schema> aSchemaProvider,
                                @Nullable final XPathPrerequisite aPrerequisite,
                                final boolean bStopValidationOnError)
  {
    this (aValidationArtefact,
          aSchemaProvider,
          aPrerequisite,
          bStopValidationOnError,
          aPrerequisite == null ? null : aPrerequisite.getNamespaceContext ());
  }

  /**
   * Constructor
   *
   * @param aValidationArtefact
   *        The validation artefact. May not be <code>null</code>.
   * @param aSchemaProvider
   *        The provider of the XML Schema. May not be <code>null</code>.
   * @param aPrerequisite
   *        An optional prerequisite. If it is not fulfilled by the document to be validated, the
   *        validation layer is not applicable. May be <code>null</code>.
   * @param bStopValidationOnError
   *        <code>true</code> to stop the validation if this executor finds an error.
   * @param aNamespaceContext
   *        The namespace context the executor was configured with. It is kept, so that it is
   *        available when deriving a new executor via
   *        {@link ValidationExecutorXSDBuilder#ValidationExecutorXSDBuilder(ValidationExecutorXSD)}.
   *        A copy is stored. May be <code>null</code>.
   * @since 13.0.1
   */
  public ValidationExecutorXSD (@NonNull final IValidationArtefact aValidationArtefact,
                                @NonNull final Supplier <? extends Schema> aSchemaProvider,
                                @Nullable final XPathPrerequisite aPrerequisite,
                                final boolean bStopValidationOnError,
                                @Nullable final IIterableNamespaceContext aNamespaceContext)
  {
    super (aValidationArtefact, bStopValidationOnError);
    ValueEnforcer.isTrue (() -> aValidationArtefact.getValidationType ().getBaseType ().isXSD (),
                          "Artifact is not an XSD");
    ValueEnforcer.notNull (aSchemaProvider, "SchemaProvider");

    m_aSchemaProvider = aSchemaProvider;
    m_aPrerequisite = aPrerequisite;
    m_aNamespaceContext = aNamespaceContext == null ? null : new MapBasedNamespaceContext (aNamespaceContext);
  }

  @NonNull
  public final Supplier <? extends Schema> getSchemaProvider ()
  {
    return m_aSchemaProvider;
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
   * @return A copy of the namespace context this executor was configured with. It is used for the
   *         prerequisite XPath. May be <code>null</code>.
   * @since 13.0.1
   */
  @Nullable
  @ReturnsMutableCopy
  public final MapBasedNamespaceContext getNamespaceContext ()
  {
    return m_aNamespaceContext == null ? null : m_aNamespaceContext.getClone ();
  }

  @NonNull
  public ValidationExecutorXSD getWithStopValidationOnError (final boolean bStopValidationOnError)
  {
    if (bStopValidationOnError == isStopValidationOnError ())
      return this;
    return new ValidationExecutorXSD (getValidationArtefact (),
                                      m_aSchemaProvider,
                                      m_aPrerequisite,
                                      bStopValidationOnError,
                                      m_aNamespaceContext);
  }

  private void _addNotXMLError (@NonNull final ErrorList aErrorList, @NonNull final IllegalArgumentException ex)
  {
    // Happens when non-XML document is trying to be parsed
    if (ex.getCause () instanceof final SAXParseException aSaxParseEx)
    {
      aErrorList.add (AbstractSAXErrorHandler.getSaxParseError (EErrorLevel.FATAL_ERROR, aSaxParseEx));
    }
    else
    {
      aErrorList.add (SingleError.builderFatalError ()
                                 .errorLocation (new SimpleLocation (getValidationArtefact ().getRuleResourcePath ()))
                                 .errorText ("The document to be validated is not an XML document")
                                 .linkedException (ex)
                                 .build ());
    }
  }

  @NonNull
  public ValidationResult applyValidation (@NonNull final IValidationSourceXML aSource,
                                           @NonNull final ValidationContext aContext)
  {
    ValueEnforcer.notNull (aSource, "Source");
    final IValidationArtefact aVA = getValidationArtefact ();

    final StopWatch aSW = StopWatch.createdStarted ();

    // The source that is validated - only resolved upfront if a prerequisite is present
    Source aTransformSource = null;
    if (m_aPrerequisite != null)
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Using XSD prerequisite path '" + m_aPrerequisite.getXPath () + "'");

      try
      {
        aTransformSource = aSource.getAsTransformSource ();
      }
      catch (final IllegalArgumentException ex)
      {
        final ErrorList aErrorList = new ErrorList ();
        _addNotXMLError (aErrorList, ex);
        return createValidationResult (aErrorList, aContext, aSW.stopAndGetDuration ());
      }

      // Evaluate on the same node that is validated (for partial sources this is a standalone
      // document)
      final Node aNode = aTransformSource instanceof final DOMSource aDOMSource ? aDOMSource.getNode ()
                                                                                : aSource.getNode ();
      try
      {
        if (!m_aPrerequisite.isFulfilled (aNode))
        {
          LOGGER.info ("Ignoring validation artefact " +
                       aVA.getRuleResourcePath () +
                       " because the prerequisite XPath expression '" +
                       m_aPrerequisite.getXPath () +
                       "' is not fulfilled.");
          return ValidationResult.createNotApplicableResult (aVA, aSW.stopAndGetDuration ());
        }
      }
      catch (final XPathExpressionException | IllegalArgumentException ex)
      {
        // Catch errors in prerequisite XPaths - most likely because of missing namespace prefixes
        final String sErrorMsg = "Failed to verify if validation artefact " +
                                 aVA.getRuleResourcePath () +
                                 " matches the prerequisite XPath expression '" +
                                 m_aPrerequisite.getXPath () +
                                 "' - ignoring validation artefact.";
        LOGGER.error (sErrorMsg, ex);
        final ErrorList aErrorList = new ErrorList (SingleError.builderError ()
                                                               .errorText (sErrorMsg)
                                                               .linkedException (ex)
                                                               .build ());
        return createValidationResult (aErrorList, aContext, aSW.stopAndGetDuration ());
      }
    }

    // Find the XML schema required for validation
    // as we don't have a node, we need to trust the implementation class
    final Schema aSchema = m_aSchemaProvider.get ();
    assert aSchema != null;

    final ErrorList aErrorList = new ErrorList ();
    try
    {
      // Apply the XML schema validation
      XMLSchemaValidationHelper.validate (aSchema,
                                          aTransformSource != null ? aTransformSource : aSource.getAsTransformSource (),
                                          aErrorList,
                                          aContext.locale ());
    }
    catch (final IllegalArgumentException ex)
    {
      _addNotXMLError (aErrorList, ex);
    }
    // Build result object
    return createValidationResult (aErrorList, aContext, aSW.stopAndGetDuration ());
  }

  @Override
  public boolean equals (final Object o)
  {
    if (o == this)
      return true;
    if (!super.equals (o))
      return false;
    final ValidationExecutorXSD rhs = (ValidationExecutorXSD) o;
    return EqualsHelper.equals (m_aPrerequisite, rhs.m_aPrerequisite) &&
           EqualsHelper.equals (m_aNamespaceContext, rhs.m_aNamespaceContext);
  }

  @Override
  public int hashCode ()
  {
    return HashCodeGenerator.getDerived (super.hashCode ())
                            .append (m_aPrerequisite)
                            .append (m_aNamespaceContext)
                            .getHashCode ();
  }

  @Override
  public String toString ()
  {
    return ToStringGenerator.getDerived (super.toString ())
                            .append ("SchemaProvider", m_aSchemaProvider)
                            .appendIfNotNull ("Prerequisite", m_aPrerequisite)
                            .appendIfNotNull ("NamespaceContext", m_aNamespaceContext)
                            .getToString ();
  }

  /**
   * Create a new instance based on a single standalone XSD
   *
   * @param aXSDRes
   *        The XSD resource to use. May not be <code>null</code>.
   * @return A new validator that uses the supplied resource for the filename and uses
   *         {@link XMLSchemaCache} to resolve the XML Schema object.
   */
  @NonNull
  public static ValidationExecutorXSD create (@NonNull final IReadableResource aXSDRes)
  {
    ValueEnforcer.notNull (aXSDRes, "XSDRes");
    return new ValidationExecutorXSD (new ValidationArtefact (EValidationType.XSD, aXSDRes),
                                      () -> XMLSchemaCache.getInstance ().getSchema (aXSDRes));
  }

  /**
   * Create a new instance based on one or more XSDs
   *
   * @param aXSDRes
   *        The XSD resources to use. May neither be <code>null</code> nor empty.
   * @return A new validator that uses the last resource for the filename uses
   *         {@link XMLSchemaCache} to resolve the XML Schema object.
   * @since 6.0.4
   */
  @NonNull
  public static ValidationExecutorXSD create (@NonNull @Nonempty final IReadableResource... aXSDRes)
  {
    ValueEnforcer.notEmptyNoNullValue (aXSDRes, "XSDRes");

    // The last one is the important one for the name
    return new ValidationExecutorXSD (new ValidationArtefact (EValidationType.XSD, ArrayHelper.getLast (aXSDRes)),
                                      () -> XMLSchemaCache.getInstance ().getSchema (aXSDRes));
  }

  /**
   * Create a new instance based on one or more XSDs
   *
   * @param aXSDRes
   *        The XSD resources to use. May neither be <code>null</code> nor empty.
   * @return A new validator that uses the last resource for the filename uses
   *         {@link XMLSchemaCache} to resolve the XML Schema object.
   * @since 6.0.4
   */
  @NonNull
  public static ValidationExecutorXSD create (@NonNull @Nonempty final List <? extends IReadableResource> aXSDRes)
  {
    ValueEnforcer.notEmptyNoNullValue (aXSDRes, "XSDRes");

    // The last one is the important one for the name
    return new ValidationExecutorXSD (new ValidationArtefact (EValidationType.XSD, aXSDRes.getLast ()),
                                      () -> XMLSchemaCache.getInstance ().getSchema (aXSDRes));
  }
}
