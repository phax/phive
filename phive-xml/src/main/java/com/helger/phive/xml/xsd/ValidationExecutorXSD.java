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
import java.util.Locale;
import java.util.function.Supplier;
import javax.xml.transform.Source;
import javax.xml.transform.dom.DOMSource;
import javax.xml.validation.Schema;
import javax.xml.xpath.XPath;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Node;
import org.xml.sax.SAXParseException;

import com.helger.annotation.Nonempty;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.annotation.style.ReturnsMutableObject;
import com.helger.base.array.ArrayHelper;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.equals.EqualsHelper;
import com.helger.base.hashcode.HashCodeGenerator;
import com.helger.base.location.SimpleLocation;
import com.helger.base.string.StringHelper;
import com.helger.base.timing.StopWatch;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.io.resource.IReadableResource;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.artefact.IValidationArtefact;
import com.helger.phive.api.artefact.ValidationArtefact;
import com.helger.phive.api.executor.AbstractValidationExecutor;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.validity.IValidityDeterminator;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.xml.XMLHelper;
import com.helger.xml.namespace.IIterableNamespaceContext;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.sax.AbstractSAXErrorHandler;
import com.helger.xml.schema.XMLSchemaCache;
import com.helger.xml.schema.XMLSchemaValidationHelper;
import com.helger.xml.xpath.XPathExpressionHelper;
import com.helger.xml.xpath.XPathHelper;

/**
 * Implementation of {@link AbstractValidationExecutor} for XML Schema validation.
 *
 * @author Philip Helger
 */
public class ValidationExecutorXSD extends AbstractValidationExecutor <IValidationSourceXML, ValidationExecutorXSD>
{
  private static final Logger LOGGER = LoggerFactory.getLogger (ValidationExecutorXSD.class);

  private final Supplier <? extends Schema> m_aSchemaProvider;
  private final String m_sPrerequisiteXPath;
  private final MapBasedNamespaceContext m_aNamespaceContext;

  public ValidationExecutorXSD (@NonNull final IValidationArtefact aValidationArtefact,
                                @NonNull final Supplier <? extends Schema> aSchemaProvider)
  {
    this (aValidationArtefact, aSchemaProvider, null, null);
  }

  /**
   * Constructor
   *
   * @param aValidationArtefact
   *        The validation artefact. May not be <code>null</code>.
   * @param aSchemaProvider
   *        The provider of the XML Schema. May not be <code>null</code>.
   * @param sPrerequisiteXPath
   *        An optional XPath expression evaluating to a boolean. If it evaluates to
   *        <code>false</code> on the document to be validated, the validation is skipped. May be
   *        <code>null</code>.
   * @param aNamespaceContext
   *        The namespace context used to evaluate the prerequisite XPath expression. May be
   *        <code>null</code>.
   * @since 12.5.0
   */
  public ValidationExecutorXSD (@NonNull final IValidationArtefact aValidationArtefact,
                                @NonNull final Supplier <? extends Schema> aSchemaProvider,
                                @Nullable final String sPrerequisiteXPath,
                                @Nullable final IIterableNamespaceContext aNamespaceContext)
  {
    super (aValidationArtefact);
    ValueEnforcer.isTrue (() -> aValidationArtefact.getValidationType ().getBaseType ().isXSD (),
                          "Artifact is not an XSD");
    ValueEnforcer.notNull (aSchemaProvider, "SchemaProvider");

    m_aSchemaProvider = aSchemaProvider;
    m_sPrerequisiteXPath = sPrerequisiteXPath;
    // Create a copy on demand
    m_aNamespaceContext = aNamespaceContext == null ? null : new MapBasedNamespaceContext (aNamespaceContext);

    // By default, if an error occurs in an XSD, we don't continue with further
    // validation layers
    setStopValidationOnError (true);
  }

  @NonNull
  public final Supplier <? extends Schema> getSchemaProvider ()
  {
    return m_aSchemaProvider;
  }

  /**
   * @return The optional prerequisite XPath expression. May be <code>null</code>.
   * @since 12.5.0
   */
  @Nullable
  public final String getPrerequisiteXPath ()
  {
    return m_sPrerequisiteXPath;
  }

  /**
   * @return A copy of the namespace context used for the prerequisite XPath expression. May be
   *         <code>null</code>.
   * @since 12.5.0
   */
  @Nullable
  @ReturnsMutableObject
  public final MapBasedNamespaceContext getNamespaceContext ()
  {
    return m_aNamespaceContext == null ? null : m_aNamespaceContext.getClone ();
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
                                           @NonNull final IValidityDeterminator <IValidationSourceXML> aValidityDeterminator,
                                           @Nullable final Locale aLocale)
  {
    ValueEnforcer.notNull (aSource, "Source");
    final IValidationArtefact aVA = getValidationArtefact ();

    final StopWatch aSW = StopWatch.createdStarted ();

    // The source that is validated - only resolved upfront if a prerequisite is present
    Source aTransformSource = null;
    if (StringHelper.isNotEmpty (m_sPrerequisiteXPath))
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Using XSD prerequisite path '" + m_sPrerequisiteXPath + "'");

      try
      {
        aTransformSource = aSource.getAsTransformSource ();
      }
      catch (final IllegalArgumentException ex)
      {
        final ErrorList aErrorList = new ErrorList ();
        _addNotXMLError (aErrorList, ex);
        return createValidationResult (aErrorList,
                                       aValidityDeterminator.getValidity (this, aErrorList),
                                       aSW.stopAndGetDuration ());
      }

      // Evaluate on the same node that is validated (for partial sources this is a standalone
      // document)
      final Node aNode = aTransformSource instanceof final DOMSource aDOMSource ? aDOMSource.getNode ()
                                                                                : aSource.getNode ();

      final XPath aXPathContext = XPathHelper.createNewXPath ();
      if (m_aNamespaceContext != null)
        aXPathContext.setNamespaceContext (m_aNamespaceContext);
      try
      {
        final Boolean aResult = XPathExpressionHelper.evalXPathToBoolean (aXPathContext,
                                                                          m_sPrerequisiteXPath,
                                                                          XMLHelper.getOwnerDocument (aNode));
        if (aResult != null && !aResult.booleanValue ())
        {
          LOGGER.info ("Ignoring validation artefact " +
                       aVA.getRuleResourcePath () +
                       " because the prerequisite XPath expression '" +
                       m_sPrerequisiteXPath +
                       "' is not fulfilled.");
          return ValidationResult.createNotApplicableResult (aVA, aSW.stopAndGetDuration ());
        }
      }
      catch (final IllegalArgumentException ex)
      {
        // Catch errors in prerequisite XPaths - most likely because of missing namespace prefixes
        final String sErrorMsg = "Failed to verify if validation artefact " +
                                 aVA.getRuleResourcePath () +
                                 " matches the prerequisite XPath expression '" +
                                 m_sPrerequisiteXPath +
                                 "' - ignoring validation artefact.";
        LOGGER.error (sErrorMsg, ex);
        final ErrorList aErrorList = new ErrorList (SingleError.builderError ()
                                                               .errorText (sErrorMsg)
                                                               .linkedException (ex)
                                                               .build ());
        return createValidationResult (aErrorList,
                                       aValidityDeterminator.getValidity (this, aErrorList),
                                       aSW.stopAndGetDuration ());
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
                                          aTransformSource != null ? aTransformSource
                                                                   : aSource.getAsTransformSource (),
                                          aErrorList,
                                          aLocale);
    }
    catch (final IllegalArgumentException ex)
    {
      _addNotXMLError (aErrorList, ex);
    }
    // Build result object
    return createValidationResult (aErrorList,
                                   aValidityDeterminator.getValidity (this, aErrorList),
                                   aSW.stopAndGetDuration ());
  }

  @NonNull
  @ReturnsMutableCopy
  public ValidationExecutorXSD getClone ()
  {
    final ValidationExecutorXSD ret = new ValidationExecutorXSD (getValidationArtefact (),
                                                                 m_aSchemaProvider,
                                                                 m_sPrerequisiteXPath,
                                                                 m_aNamespaceContext);
    ret.setStopValidationOnError (isStopValidationOnError ());
    return ret;
  }

  @Override
  public boolean equals (final Object o)
  {
    if (o == this)
      return true;
    if (!super.equals (o))
      return false;
    final ValidationExecutorXSD rhs = (ValidationExecutorXSD) o;
    return EqualsHelper.equals (m_sPrerequisiteXPath, rhs.m_sPrerequisiteXPath) &&
           EqualsHelper.equals (m_aNamespaceContext, rhs.m_aNamespaceContext);
  }

  @Override
  public int hashCode ()
  {
    return HashCodeGenerator.getDerived (super.hashCode ())
                            .append (m_sPrerequisiteXPath)
                            .append (m_aNamespaceContext)
                            .getHashCode ();
  }

  @Override
  public String toString ()
  {
    return ToStringGenerator.getDerived (super.toString ())
                            .append ("SchemaProvider", m_aSchemaProvider)
                            .appendIfNotNull ("PrerequisiteXPath", m_sPrerequisiteXPath)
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
