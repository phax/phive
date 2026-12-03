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
package com.helger.phive.xml.schematron;

import java.time.Clock;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import javax.xml.transform.Source;
import javax.xml.transform.dom.DOMSource;
import javax.xml.xpath.XPath;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import com.helger.annotation.Nonempty;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.annotation.style.ReturnsMutableObject;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.equals.EqualsHelper;
import com.helger.base.hashcode.HashCodeGenerator;
import com.helger.base.location.SimpleLocation;
import com.helger.base.string.StringHelper;
import com.helger.base.timing.StopWatch;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.base.wrapper.Wrapper;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.level.IErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.io.resource.IReadableResource;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.IValidationType;
import com.helger.phive.api.artefact.IValidationArtefact;
import com.helger.phive.api.execute.IValidationExecutorCacheSupport;
import com.helger.phive.api.executor.AbstractValidationExecutor;
import com.helger.phive.api.executor.IValidationExecutor;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.validity.IValidityDeterminator;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.schematron.AbstractSchematronResource;
import com.helger.schematron.SchematronResourceHelper;
import com.helger.schematron.api.xslt.processor.ISchematronXsltProcessor;
import com.helger.schematron.purexslt.xslt.EPureXsltVersion;
import com.helger.schematron.saxon.SaxonDOMSource;
import com.helger.schematron.saxon.SaxonXsltProcessor;
import com.helger.schematron.svrl.SVRLFailedAssert;
import com.helger.schematron.svrl.SVRLHelper;
import com.helger.schematron.svrl.SVRLMarshaller;
import com.helger.schematron.svrl.SVRLResourceError.SVRLErrorBuilder;
import com.helger.schematron.svrl.SVRLSuccessfulReport;
import com.helger.schematron.svrl.jaxb.SchematronOutputType;
import com.helger.xml.XMLHelper;
import com.helger.xml.namespace.IIterableNamespaceContext;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.serialize.read.DOMReaderSettings;
import com.helger.xml.serialize.write.XMLWriter;
import com.helger.xml.xpath.XPathExpressionHelper;
import com.helger.xml.xpath.XPathHelper;

/**
 * Implementation of {@link IValidationExecutor} for Schematron validation.
 *
 * @author Philip Helger
 */
public class ValidationExecutorSchematron extends
                                          AbstractValidationExecutor <IValidationSourceXML, ValidationExecutorSchematron>
                                          implements
                                          IValidationExecutorCacheSupport
{
  public static final String IN_MEMORY_RESOURCE_NAME = "in-memory-data";
  /**
   * By default the SVRL created by the Schematron engine is <b>not</b> validated against the SVRL
   * XML Schema, so that SVRL created by XSLTs built with a different ph-schematron version can
   * still be read.
   */
  public static final boolean DEFAULT_VALIDATE_SVRL = false;

  /**
   * The name of the XSLT parameter that ph-schematron uses for the Schematron phase. It cannot be
   * used as a custom parameter - use {@link #setPhase(String)} instead.
   *
   * @since 12.5.0
   */
  public static final String PARAMETER_PHASE = "phase";

  /**
   * The name of the XSLT parameter that ph-schematron uses for the language code. It cannot be used
   * as a custom parameter, as it is derived from the locale of the validation.
   *
   * @since 12.5.0
   */
  public static final String PARAMETER_LANG_CODE = "langCode";

  /**
   * The ID of the XSLT processor that is used if none is set explicitly.
   *
   * @see #setXsltProcessor(ISchematronXsltProcessor)
   * @since 13.0.0
   */
  public static final String DEFAULT_XSLT_PROCESSOR_ID = SaxonXsltProcessor.ID;

  private static final Logger LOGGER = LoggerFactory.getLogger (ValidationExecutorSchematron.class);

  /**
   * The XSLT processor used if none is set. It is always passed explicitly to ph-schematron, as
   * phive has both Saxon and phoxtrot on the class path.
   */
  private static final ISchematronXsltProcessor DEFAULT_XSLT_PROCESSOR = new SaxonXsltProcessor ();

  private final String m_sPrerequisiteXPath;
  private final MapBasedNamespaceContext m_aNamespaceContext;
  private boolean m_bCacheSchematron = IValidationExecutorCacheSupport.DEFAULT_CACHE;
  private boolean m_bValidateSVRL = DEFAULT_VALIDATE_SVRL;
  private ICommonsMap <String, CustomErrorDetails> m_aCustomErrorDetails;
  private String m_sPhase;
  private final ICommonsOrderedMap <String, String> m_aParameters = new CommonsLinkedHashMap <> ();
  private ISchematronXsltProcessor m_aXsltProcessor;
  private ZoneId m_aTimeZone;

  /**
   * Check if the provided validation type can be executed by this class.
   *
   * @param aValidationType
   *        The validation type to check. May not be <code>null</code>.
   * @return <code>true</code> if it is a Schematron validation type supported by this executor.
   * @since 13.0.0
   */
  public static boolean isValidationTypeSupported (@NonNull final IValidationType aValidationType)
  {
    return switch (aValidationType)
    {
      case EValidationType.SCHEMATRON_PURE_XPATH2,
           EValidationType.SCHEMATRON_PURE_XSLT1,
           EValidationType.SCHEMATRON_PURE_XSLT2,
           EValidationType.SCHEMATRON_PURE_XSLT3,
           EValidationType.SCHEMATRON_SCH_ISO_XSLT2,
           EValidationType.SCHEMATRON_SCHXSLT1_XSLT1,
           EValidationType.SCHEMATRON_SCHXSLT1_XSLT2,
           EValidationType.SCHEMATRON_SCHXSLT2_XSLT3,
           EValidationType.SCHEMATRON_XSLT1,
           EValidationType.SCHEMATRON_XSLT2,
           EValidationType.SCHEMATRON_XSLT3,
           EValidationType.SCHEMATRON_OIOUBL -> true;
      default -> false;
    };
  }

  public ValidationExecutorSchematron (@NonNull final IValidationArtefact aValidationArtefact,
                                       @Nullable final String sPrerequisiteXPath,
                                       @Nullable final IIterableNamespaceContext aNamespaceContext)
  {
    super (aValidationArtefact);
    ValueEnforcer.isTrue (() -> isValidationTypeSupported (aValidationArtefact.getValidationType ()),
                          () -> "The validation type " +
                                aValidationArtefact.getValidationType () +
                                " is not supported by this executor");

    m_sPrerequisiteXPath = sPrerequisiteXPath;
    // Create a copy on demand
    m_aNamespaceContext = aNamespaceContext == null ? null : new MapBasedNamespaceContext (aNamespaceContext);
  }

  /**
   * @return The optional prerequisite XPath expression, that needs to evaluate to boolean:true
   *         before the Schematron is applied. May be <code>null</code>.
   */
  @Nullable
  public final String getPrerequisiteXPath ()
  {
    return m_sPrerequisiteXPath;
  }

  /**
   * @return The namespace context to be used for creating error messages. May be <code>null</code>.
   */
  @Nullable
  @ReturnsMutableObject
  public final MapBasedNamespaceContext getNamespaceContext ()
  {
    return m_aNamespaceContext == null ? null : m_aNamespaceContext.getClone ();
  }

  public final boolean isCacheArtefact ()
  {
    return m_bCacheSchematron;
  }

  @NonNull
  public final ValidationExecutorSchematron setCacheArtefact (final boolean bCacheArtefact)
  {
    m_bCacheSchematron = bCacheArtefact;
    return this;
  }

  /**
   * @return <code>true</code> if the SVRL created by the Schematron engine is validated against the
   *         SVRL XML Schema, <code>false</code> if not. The default is
   *         {@link #DEFAULT_VALIDATE_SVRL}.
   * @since 12.1.0
   */
  public final boolean isValidateSVRL ()
  {
    return m_bValidateSVRL;
  }

  /**
   * Enable or disable the validation of the created SVRL against the SVRL XML Schema. This must be
   * disabled (the default) if the Schematron XSLT was created with a different ph-schematron
   * version that emits SVRL not matching the currently bundled SVRL XML Schema.
   *
   * @param bValidateSVRL
   *        <code>true</code> to validate the SVRL against the XML Schema, <code>false</code> to
   *        skip the SVRL schema validation.
   * @return this for chaining
   * @since 12.1.0
   */
  @NonNull
  public final ValidationExecutorSchematron setValidateSVRL (final boolean bValidateSVRL)
  {
    m_bValidateSVRL = bValidateSVRL;
    return this;
  }

  /**
   * Check if the provided validation type supports the selection of a Schematron phase. This is
   * the case for all types that work on a Schematron (and not on a prebuilt XSLT).
   *
   * @param aValidationType
   *        The validation type to check. May not be <code>null</code>.
   * @return <code>true</code> if a phase can be set, <code>false</code> if not.
   * @see #setPhase(String)
   * @since 12.5.0
   */
  public static boolean isPhaseSupported (@NonNull final IValidationType aValidationType)
  {
    return switch (aValidationType)
    {
      case EValidationType.SCHEMATRON_PURE_XPATH2,
           EValidationType.SCHEMATRON_PURE_XSLT1,
           EValidationType.SCHEMATRON_PURE_XSLT2,
           EValidationType.SCHEMATRON_PURE_XSLT3,
           EValidationType.SCHEMATRON_SCH_ISO_XSLT2,
           EValidationType.SCHEMATRON_SCHXSLT1_XSLT1,
           EValidationType.SCHEMATRON_SCHXSLT1_XSLT2,
           EValidationType.SCHEMATRON_SCHXSLT2_XSLT3 -> true;
      default -> false;
    };
  }

  /**
   * Check if the provided validation type supports custom XSLT parameters. This is the case for all
   * XSLT based types, but not for the pure engines.
   *
   * @param aValidationType
   *        The validation type to check. May not be <code>null</code>.
   * @return <code>true</code> if parameters can be set, <code>false</code> if not.
   * @see #addParameter(String, String)
   * @since 12.5.0
   */
  public static boolean isParameterSupported (@NonNull final IValidationType aValidationType)
  {
    return switch (aValidationType)
    {
      case EValidationType.SCHEMATRON_SCH_ISO_XSLT2,
           EValidationType.SCHEMATRON_SCHXSLT1_XSLT1,
           EValidationType.SCHEMATRON_SCHXSLT1_XSLT2,
           EValidationType.SCHEMATRON_SCHXSLT2_XSLT3,
           EValidationType.SCHEMATRON_XSLT1,
           EValidationType.SCHEMATRON_XSLT2,
           EValidationType.SCHEMATRON_XSLT3,
           EValidationType.SCHEMATRON_OIOUBL -> true;
      default -> false;
    };
  }

  /**
   * Check if the provided validation type supports the selection of the XSLT processor. This is the
   * case for all XSLT based types, but not for the pure XPath engine.
   *
   * @param aValidationType
   *        The validation type to check. May not be <code>null</code>.
   * @return <code>true</code> if the XSLT processor can be set, <code>false</code> if not.
   * @see #setXsltProcessor(ISchematronXsltProcessor)
   * @since 13.0.0
   */
  public static boolean isXsltProcessorSupported (@NonNull final IValidationType aValidationType)
  {
    return switch (aValidationType)
    {
      case EValidationType.SCHEMATRON_PURE_XSLT1,
           EValidationType.SCHEMATRON_PURE_XSLT2,
           EValidationType.SCHEMATRON_PURE_XSLT3,
           EValidationType.SCHEMATRON_SCH_ISO_XSLT2,
           EValidationType.SCHEMATRON_SCHXSLT1_XSLT1,
           EValidationType.SCHEMATRON_SCHXSLT1_XSLT2,
           EValidationType.SCHEMATRON_SCHXSLT2_XSLT3,
           EValidationType.SCHEMATRON_XSLT1,
           EValidationType.SCHEMATRON_XSLT2,
           EValidationType.SCHEMATRON_XSLT3,
           EValidationType.SCHEMATRON_OIOUBL -> true;
      default -> false;
    };
  }

  /**
   * @return The XSLT processor that was set explicitly. May be <code>null</code>, in which case the
   *         XSLT processor with the ID {@link #DEFAULT_XSLT_PROCESSOR_ID} is used.
   * @since 13.0.0
   */
  @Nullable
  public final ISchematronXsltProcessor getXsltProcessor ()
  {
    return m_aXsltProcessor;
  }

  /**
   * Set the XSLT processor (e.g. Saxon or phoxtrot) that compiles and runs the Schematron XSLT.
   *
   * @param aXsltProcessor
   *        The XSLT processor to use. May be <code>null</code> to use the XSLT processor with the ID
   *        {@link #DEFAULT_XSLT_PROCESSOR_ID}.
   * @return this for chaining
   * @throws IllegalStateException
   *         if an XSLT processor is set and the validation type does not support it
   * @see #isXsltProcessorSupported(IValidationType)
   * @since 13.0.0
   */
  @NonNull
  public final ValidationExecutorSchematron setXsltProcessor (@Nullable final ISchematronXsltProcessor aXsltProcessor)
  {
    final IValidationType aVT = getValidationArtefact ().getValidationType ();
    if (aXsltProcessor != null && !isXsltProcessorSupported (aVT))
      throw new IllegalStateException ("The validation type " + aVT + " does not support the selection of the XSLT processor");
    m_aXsltProcessor = aXsltProcessor;
    return this;
  }

  @NonNull
  private ISchematronXsltProcessor _getEffectiveXsltProcessor ()
  {
    return m_aXsltProcessor != null ? m_aXsltProcessor : DEFAULT_XSLT_PROCESSOR;
  }

  /**
   * Check if the provided validation type supports setting the time zone of the current date and
   * time. This is the case for all XSLT based types, but not for the pure XPath engine.
   *
   * @param aValidationType
   *        The validation type to check. May not be <code>null</code>.
   * @return <code>true</code> if the time zone can be set, <code>false</code> if not.
   * @see #setTimeZone(ZoneId)
   * @since 13.0.0
   */
  public static boolean isTimeZoneSupported (@NonNull final IValidationType aValidationType)
  {
    return switch (aValidationType)
    {
      case EValidationType.SCHEMATRON_PURE_XSLT1,
           EValidationType.SCHEMATRON_PURE_XSLT2,
           EValidationType.SCHEMATRON_PURE_XSLT3,
           EValidationType.SCHEMATRON_SCH_ISO_XSLT2,
           EValidationType.SCHEMATRON_SCHXSLT1_XSLT1,
           EValidationType.SCHEMATRON_SCHXSLT1_XSLT2,
           EValidationType.SCHEMATRON_SCHXSLT2_XSLT3,
           EValidationType.SCHEMATRON_XSLT1,
           EValidationType.SCHEMATRON_XSLT2,
           EValidationType.SCHEMATRON_XSLT3,
           EValidationType.SCHEMATRON_OIOUBL -> true;
      default -> false;
    };
  }

  /**
   * @return The time zone of the current date and time of each validation. May be
   *         <code>null</code>, in which case the default time zone of the system is used.
   * @since 13.0.0
   */
  @Nullable
  public final ZoneId getTimeZone ()
  {
    return m_aTimeZone;
  }

  /**
   * Set the time zone in which the current date and time (<code>fn:current-dateTime()</code>,
   * <code>fn:current-date()</code> and <code>fn:current-time()</code>) is determined. The offset of
   * this time zone at the moment of the validation is also the implicit time zone, that applies to
   * all date and time values without a time zone (like a <code>cbc:IssueDate</code>). This makes
   * rules like "the issue date must not be in the future" independent of the time zone of the
   * machine running the validation. The current date and time is still determined anew for every
   * validation.
   *
   * @param aTimeZone
   *        The time zone to use, e.g. <code>ZoneId.of ("Asia/Riyadh")</code>. May be
   *        <code>null</code> to use the default time zone of the system.
   * @return this for chaining
   * @throws IllegalStateException
   *         if a time zone is set and the validation type does not support it
   * @see #isTimeZoneSupported(IValidationType)
   * @since 13.0.0
   */
  @NonNull
  public final ValidationExecutorSchematron setTimeZone (@Nullable final ZoneId aTimeZone)
  {
    final IValidationType aVT = getValidationArtefact ().getValidationType ();
    if (aTimeZone != null && !isTimeZoneSupported (aVT))
      throw new IllegalStateException ("The validation type " + aVT + " does not support setting the time zone");
    m_aTimeZone = aTimeZone;
    return this;
  }

  /**
   * @return The Schematron phase to be used. May be <code>null</code> to use the default phase.
   * @since 12.5.0
   */
  @Nullable
  public final String getPhase ()
  {
    return m_sPhase;
  }

  /**
   * Set the Schematron phase to be used.
   *
   * @param sPhase
   *        The phase to use. May be <code>null</code> to use the default phase of the Schematron.
   * @return this for chaining
   * @throws IllegalStateException
   *         if a phase is set and the validation type does not support phases
   * @see #isPhaseSupported(IValidationType)
   * @since 12.5.0
   */
  @NonNull
  public final ValidationExecutorSchematron setPhase (@Nullable final String sPhase)
  {
    final IValidationType aVT = getValidationArtefact ().getValidationType ();
    if (sPhase != null && !isPhaseSupported (aVT))
      throw new IllegalStateException ("The validation type " + aVT + " does not support a Schematron phase");
    m_sPhase = sPhase;
    return this;
  }

  /**
   * @return <code>true</code> if at least one custom XSLT parameter is present.
   * @since 12.5.0
   */
  public final boolean hasParameters ()
  {
    return m_aParameters.isNotEmpty ();
  }

  /**
   * @return A copy of all custom XSLT parameters in the order they were added. Never
   *         <code>null</code>.
   * @since 12.5.0
   */
  @NonNull
  @ReturnsMutableCopy
  public final ICommonsOrderedMap <String, String> getAllParameters ()
  {
    return m_aParameters.getClone ();
  }

  /**
   * Add a custom XSLT parameter that is passed to the Schematron engine. The XSLT based engines
   * that compile a Schematron use it both for the compilation and for the validation.
   *
   * @param sName
   *        The parameter name. May neither be <code>null</code> nor empty and may not be
   *        {@link #PARAMETER_PHASE} or {@link #PARAMETER_LANG_CODE}.
   * @param sValue
   *        The parameter value. May not be <code>null</code>.
   * @return this for chaining
   * @throws IllegalStateException
   *         if the validation type does not support parameters
   * @see #isParameterSupported(IValidationType)
   * @since 12.5.0
   */
  @NonNull
  public final ValidationExecutorSchematron addParameter (@NonNull @Nonempty final String sName,
                                                          @NonNull final String sValue)
  {
    ValueEnforcer.notEmpty (sName, "Name");
    ValueEnforcer.isFalse ( () -> PARAMETER_PHASE.equals (sName) || PARAMETER_LANG_CODE.equals (sName),
                           () -> "The parameter name '" + sName + "' is reserved");
    ValueEnforcer.notNull (sValue, "Value");
    final IValidationType aVT = getValidationArtefact ().getValidationType ();
    if (!isParameterSupported (aVT))
      throw new IllegalStateException ("The validation type " + aVT + " does not support XSLT parameters");
    m_aParameters.put (sName, sValue);
    return this;
  }

  /**
   * Add multiple custom XSLT parameters.
   *
   * @param aParameters
   *        The parameters to add. May be <code>null</code>.
   * @return this for chaining
   * @see #addParameter(String, String)
   * @since 12.5.0
   */
  @NonNull
  public final ValidationExecutorSchematron addParameters (@Nullable final Map <String, String> aParameters)
  {
    if (aParameters != null)
      for (final Map.Entry <String, String> aEntry : aParameters.entrySet ())
        addParameter (aEntry.getKey (), aEntry.getValue ());
    return this;
  }

  public void ensureItemIsInCache ()
  {
    if (m_bCacheSchematron)
    {
      final AbstractSchematronResource aRes = _createSchematronResource (null, new ErrorList (), true, x -> {});
      aRes.isValidSchematron ();
      LOGGER.debug ("ValidationExecutorSchematron " +
                    getValidationArtefact ().getRuleResourcePath () +
                    " is now in the cache");
    }
  }

  /**
   * @return A copy of all custom error details, from error ID to details. Never <code>null</code>
   *         but maybe empty.
   * @since 13.0.0
   */
  @NonNull
  @ReturnsMutableCopy
  public final ICommonsMap <String, CustomErrorDetails> getAllCustomErrorDetails ()
  {
    return new CommonsHashMap <> (m_aCustomErrorDetails);
  }

  /**
   * Add a specific custom error level, that overrides the error level defined in the Schematron
   * itself.
   *
   * @param sErrorID
   *        The error ID, must match the Schematron assertion ID
   * @param aErrorDetails
   *        The new error details to use. May be more or less severe than the original one.
   * @return this for chaining
   * @see #addCustomErrorDetails(Map)
   */
  @NonNull
  public final ValidationExecutorSchematron addCustomErrorDetail (@NonNull @Nonempty final String sErrorID,
                                                                  @NonNull final CustomErrorDetails aErrorDetails)
  {
    ValueEnforcer.notEmpty (sErrorID, "ErrorID");
    ValueEnforcer.notNull (aErrorDetails, "ErrorDetails");

    if (m_aCustomErrorDetails == null)
      m_aCustomErrorDetails = new CommonsHashMap <> ();
    m_aCustomErrorDetails.put (sErrorID, aErrorDetails);
    return this;
  }

  /**
   * Add multiple specific custom error levels, that overrides the error level defined in the
   * Schematron itself.
   *
   * @param aCustomErrorLevels
   *        The map from error ID (the Schematron assertion ID) to the new error level to use. May
   *        be <code>null</code>.
   * @return this for chaining
   * @see #addCustomErrorDetail(String, CustomErrorDetails)
   */
  @NonNull
  public final ValidationExecutorSchematron addCustomErrorDetails (@Nullable final Map <String, ? extends CustomErrorDetails> aCustomErrorLevels)
  {
    if (aCustomErrorLevels != null && !aCustomErrorLevels.isEmpty ())
    {
      if (m_aCustomErrorDetails == null)
        m_aCustomErrorDetails = new CommonsHashMap <> ();
      m_aCustomErrorDetails.putAll (aCustomErrorLevels);
    }
    return this;
  }

  @NonNull
  private AbstractSchematronResource _createSchematronResource (@Nullable final Locale aLocale,
                                                                @NonNull final ErrorList aErrorList,
                                                                final boolean bUseCache,
                                                                @NonNull final Consumer <ESchematronOutput> aSpecialOutputHdl)
  {
    final IValidationArtefact aArtefact = getValidationArtefact ();

    // get the Schematron resource to be used for this validation artefact
    final IReadableResource aSCHRes = aArtefact.getRuleResource ();

    final String sLanguageCode = aLocale != null && StringHelper.isNotEmpty (aLocale.getLanguage ()) ? aLocale
                                                                                                              .getLanguage ()
                                                                                                     : null;

    final ISchematronXsltProcessor aXsltProcessor = _getEffectiveXsltProcessor ();
    // "Now" is determined by ph-schematron for every validation
    final Clock aClock = m_aTimeZone == null ? null : Clock.system (m_aTimeZone);

    final IValidationType aVT = aArtefact.getValidationType ();
    return switch (aVT)
    {
      case EValidationType.SCHEMATRON_PURE_XPATH2 -> SchematronResourceCreators.Pure.create (aSCHRes,
                                                                                            aErrorList,
                                                                                            m_sPhase,
                                                                                            bUseCache);
      case EValidationType.SCHEMATRON_PURE_XSLT1,
           EValidationType.SCHEMATRON_PURE_XSLT2,
           EValidationType.SCHEMATRON_PURE_XSLT3 -> SchematronResourceCreators.PureXslt.create (aSCHRes,
                                                                                               aErrorList,
                                                                                               EPureXsltVersion.getFromXsltVersion (aVT.getXsltVersion ()),
                                                                                               m_sPhase,
                                                                                               aXsltProcessor,
                                                                                               aClock,
                                                                                               bUseCache);
      case EValidationType.SCHEMATRON_SCH_ISO_XSLT2 -> SchematronResourceCreators.ISO.create (aSCHRes,
                                                                                             aErrorList,
                                                                                             sLanguageCode,
                                                                                             m_sPhase,
                                                                                             m_aParameters,
                                                                                             aXsltProcessor,
                                                                                             aClock,
                                                                                             bUseCache);
      case EValidationType.SCHEMATRON_SCHXSLT1_XSLT1 -> SchematronResourceCreators.SchXslt1Xslt1.create (aSCHRes,
                                                                                                        aErrorList,
                                                                                                        sLanguageCode,
                                                                                                        m_sPhase,
                                                                                                        m_aParameters,
                                                                                                        aXsltProcessor,
                                                                                                        aClock,
                                                                                                        bUseCache);
      case EValidationType.SCHEMATRON_SCHXSLT1_XSLT2 -> SchematronResourceCreators.SchXslt1.create (aSCHRes,
                                                                                                   aErrorList,
                                                                                                   sLanguageCode,
                                                                                                   m_sPhase,
                                                                                                   m_aParameters,
                                                                                                   aXsltProcessor,
                                                                                                   aClock,
                                                                                                   bUseCache);
      case EValidationType.SCHEMATRON_SCHXSLT2_XSLT3 -> SchematronResourceCreators.SchXslt2.create (aSCHRes,
                                                                                                   aErrorList,
                                                                                                   sLanguageCode,
                                                                                                   m_sPhase,
                                                                                                   m_aParameters,
                                                                                                   aXsltProcessor,
                                                                                                   aClock,
                                                                                                   bUseCache);
      case EValidationType.SCHEMATRON_XSLT1,
           EValidationType.SCHEMATRON_XSLT2,
           EValidationType.SCHEMATRON_XSLT3 -> SchematronResourceCreators.XSLT.create (aSCHRes,
                                                                                      aErrorList,
                                                                                      m_aParameters,
                                                                                      aXsltProcessor,
                                                                                      aClock,
                                                                                      bUseCache);
      case EValidationType.SCHEMATRON_OIOUBL ->
      {
        // Special output layout
        aSpecialOutputHdl.accept (ESchematronOutput.OIOUBL);
        yield SchematronResourceCreators.XSLT.create (aSCHRes,
                                                      aErrorList,
                                                      m_aParameters,
                                                      aXsltProcessor,
                                                      aClock,
                                                      bUseCache);
      }
      default -> throw new IllegalStateException ("Unsupported Schematron validation type: " + aVT);
    };
  }

  /**
   * Wrap a DOM source into a {@link SaxonDOMSource} so that Saxon builds its native tree once,
   * instead of navigating the wrapped DOM. With the wrapped DOM every sibling axis step is linear in
   * the number of siblings, which makes rules over large documents quadratic. Other XSLT processors
   * (like phoxtrot, that copies every DOM into its own tree) and the pure XPath engine treat it like
   * a regular {@link DOMSource}.
   *
   * @param aSource
   *        The source to be validated. May not be <code>null</code>.
   * @return The source to be used for Schematron validation. Never <code>null</code>.
   */
  @NonNull
  private static Source _getAsNativeTreeSource (@NonNull final Source aSource)
  {
    if (aSource instanceof final DOMSource aDOMSource && !(aSource instanceof SaxonDOMSource))
      return new SaxonDOMSource (aDOMSource.getNode (), aDOMSource.getSystemId ());
    return aSource;
  }

  @NonNull
  public ValidationResult applyValidation (@NonNull final IValidationSourceXML aSource,
                                           @NonNull final IValidityDeterminator <IValidationSourceXML> aValidityDeterminator,
                                           @Nullable final Locale aLocale)
  {
    ValueEnforcer.notNull (aSource, "Source");

    final IValidationArtefact aArtefact = getValidationArtefact ();

    final StopWatch aSW = StopWatch.createdStarted ();

    if (StringHelper.isNotEmpty (m_sPrerequisiteXPath))
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Using Schematron prerequisite path '" + m_sPrerequisiteXPath + "'");

      // In this case the Node needs to be resolved
      Node aNode = null;
      try
      {
        aNode = SchematronResourceHelper.getNodeOfSource (aSource.getAsTransformSource (), new DOMReaderSettings ());
      }
      catch (final Exception ex)
      {
        throw new IllegalStateException ("For Schematron validation to work, the source must be valid XML which it is not.",
                                         ex);
      }

      // Check if the artefact can be applied on the given document by
      // checking the prerequisite XPath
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
                       aArtefact.getRuleResourcePath () +
                       " because the prerequisite XPath expression '" +
                       m_sPrerequisiteXPath +
                       "' is not fulfilled.");
          return ValidationResult.createNotApplicableResult (aArtefact, aSW.stopAndGetDuration ());
        }
      }
      catch (final IllegalArgumentException ex)
      {
        // Catch errors in prerequisite XPaths - most likely because of
        // missing namespace prefixes...
        final String sErrorMsg = "Failed to verify if validation artefact " +
                                 aArtefact.getRuleResourcePath () +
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
    // No prerequisite or prerequisite matched
    final ErrorList aErrorList = new ErrorList ();
    final Wrapper <ESchematronOutput> aOutput = new Wrapper <> (ESchematronOutput.SVRL);
    final AbstractSchematronResource aSCH = _createSchematronResource (aLocale,
                                                                       aErrorList,
                                                                       m_bCacheSchematron,
                                                                       aOutput::set);

    try
    {
      // Main application of Schematron
      // Use the original source to eventually support streaming
      final Document aDoc = aSCH.applySchematronValidation (_getAsNativeTreeSource (aSource.getAsTransformSource ()));
      final boolean bHasResultDoc = aDoc != null && aDoc.getDocumentElement () != null;

      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("SVRL: " + XMLWriter.getNodeAsString (aDoc));

      switch (aOutput.get ())
      {
        case SVRL ->
        {
          final ErrorList aSvrlErrors = new ErrorList ();
          final SchematronOutputType aSVRL = bHasResultDoc ? new SVRLMarshaller ().setUseSchema (m_bValidateSVRL)
                                                                                  .setCollectErrors (aSvrlErrors)
                                                                                  .read (aDoc) : null;
          if (aSVRL != null)
          {
            // Valid Schematron - interpret result

            // Convert failed asserts and successful reports to error objects
            for (final SVRLFailedAssert aFailedAssert : SVRLHelper.getAllFailedAssertions (aSVRL))
              aErrorList.add (aFailedAssert.getAsResourceError (aSource.getSystemID ()));
            for (final SVRLSuccessfulReport aSuccessfulReport : SVRLHelper.getAllSuccessfulReports (aSVRL))
              aErrorList.add (aSuccessfulReport.getAsResourceError (aSource.getSystemID ()));
          }
          else
          {
            // Schematron does not create SVRL!
            LOGGER.warn ("Failed to read the result as SVRL:" +
                         (aDoc != null ? "\n" + XMLWriter.getNodeAsString (aDoc) : " no XML Document created"));
            aErrorList.add (SingleError.builderError ()
                                       .errorLocation (aArtefact.getRuleResourcePath ())
                                       .errorText ("Internal error interpreting Schematron result")
                                       .errorFieldName (aDoc != null ? XMLWriter.getNodeAsString (aDoc) : null)
                                       .build ());
            // Add all JAXB error collected during SVRL parsing
            aErrorList.addAll (aSvrlErrors);
          }
        }
        case OIOUBL ->
        {
          if (bHasResultDoc)
          {
            // interpret result
            /**
             * <pre>
             * <Schematron>
             *   <Information>Checking OIOUBL-2.02 Invoice, 2017-09-15, Version 1.9.0.34429</Information>
             *   <Error context="/Invoice">
             *     <Pattern>cbc:UBLVersionID = '2.0'</Pattern>
             *     <Description>[F-LIB001] Invalid UBLVersionID. Must be '2.0'</Description>
             *     <Xpath>/Invoice[1]</Xpath>
             *   </Error>
             * </Schematron>
             * </pre>
             */

            for (final Element eError : XMLHelper.getChildElementIterator (aDoc.getDocumentElement (), "Error"))
            {
              // final String sContext = eError.getAttribute ("context");
              final String sPattern = XMLHelper.getFirstChildElementOfName (eError, "Pattern").getTextContent ();
              final String sDescription = XMLHelper.getFirstChildElementOfName (eError, "Description")
                                                   .getTextContent ();
              final String sXPath = XMLHelper.getFirstChildElementOfName (eError, "Xpath").getTextContent ();
              aErrorList.add (new SVRLErrorBuilder (sPattern).errorLocation (new SimpleLocation (aSource.getSystemID ()))
                                                             .errorText (sDescription)
                                                             .errorFieldName (sXPath)
                                                             .build ());
            }
          }
          else
          {
            // Schematron does not create SVRL!
            LOGGER.warn ("Failed to read the result as OIOUBL result:" +
                         (aDoc != null ? "\n" + XMLWriter.getNodeAsString (aDoc) : " no XML Document created"));
            aErrorList.add (SingleError.builderError ()
                                       .errorLocation (aArtefact.getRuleResourcePath ())
                                       .errorText ("Internal error - no Schematron output created for OIOUBL")
                                       .build ());
          }
        }
        default -> throw new IllegalStateException ("Unsupported output type");
      }
    }
    catch (final Exception ex)
    {
      // Usually an error in the Schematron
      aErrorList.add (SingleError.builderError ()
                                 .errorLocation (aArtefact.getRuleResourcePath ())
                                 .errorText ("Internal error evaluating Schematron result: " + ex.getMessage ())
                                 .linkedException (ex)
                                 .build ());
    }

    // Apply custom levels
    if (m_aCustomErrorDetails != null && aErrorList.isNotEmpty ())
    {
      final ErrorList aOldErrorList = aErrorList.getClone ();
      aErrorList.clear ();
      for (final IError aCurError : aOldErrorList)
      {
        final String sErrorID = aCurError.getErrorID ();
        final CustomErrorDetails aCustomErrorDetails = m_aCustomErrorDetails.get (sErrorID);
        if (aCustomErrorDetails != null)
        {
          final IErrorLevel aErrorLevel = aCustomErrorDetails.getErrorLevel ();
          if (LOGGER.isDebugEnabled ())
            LOGGER.debug ("Changing error level of '" +
                          sErrorID +
                          "' from " +
                          aCurError.getErrorLevel ().getNumericLevel () +
                          " to " +
                          aErrorLevel +
                          " (" +
                          aErrorLevel.getNumericLevel () +
                          ")");

          // Change error level and error text
          aErrorList.add (SingleError.builder (aCurError)
                                     .errorLevel (aErrorLevel)
                                     .errorText (aCustomErrorDetails.getWithErrorTextPrefixAndSuffixApplied (aCurError.getErrorText (Locale.ROOT)))
                                     .build ());
        }
        else
        {
          // No change
          aErrorList.add (aCurError);
        }
      }
    }
    return createValidationResult (aErrorList,
                                   aValidityDeterminator.getValidity (this, aErrorList),
                                   aSW.stopAndGetDuration ());
  }

  @Nullable
  private String _getXsltProcessorID ()
  {
    return m_aXsltProcessor == null ? null : m_aXsltProcessor.getID ();
  }

  @NonNull
  @ReturnsMutableCopy
  public ValidationExecutorSchematron getClone ()
  {
    final ValidationExecutorSchematron ret = new ValidationExecutorSchematron (getValidationArtefact (),
                                                                               m_sPrerequisiteXPath,
                                                                               m_aNamespaceContext);
    ret.setStopValidationOnError (isStopValidationOnError ());
    ret.setCacheArtefact (m_bCacheSchematron);
    ret.setValidateSVRL (m_bValidateSVRL);
    if (m_aCustomErrorDetails != null)
      ret.addCustomErrorDetails (m_aCustomErrorDetails.getClone ());
    ret.setPhase (m_sPhase);
    ret.addParameters (m_aParameters);
    ret.setXsltProcessor (m_aXsltProcessor);
    ret.setTimeZone (m_aTimeZone);
    return ret;
  }

  @Override
  public boolean equals (final Object o)
  {
    if (o == this)
      return true;
    if (!super.equals (o))
      return false;
    final ValidationExecutorSchematron rhs = (ValidationExecutorSchematron) o;
    return m_bCacheSchematron == rhs.m_bCacheSchematron &&
           m_bValidateSVRL == rhs.m_bValidateSVRL &&
           EqualsHelper.equals (m_sPrerequisiteXPath, rhs.m_sPrerequisiteXPath) &&
           EqualsHelper.equals (m_aNamespaceContext, rhs.m_aNamespaceContext) &&
           EqualsHelper.equals (m_aCustomErrorDetails, rhs.m_aCustomErrorDetails) &&
           EqualsHelper.equals (m_sPhase, rhs.m_sPhase) &&
           m_aParameters.equals (rhs.m_aParameters) &&
           EqualsHelper.equals (_getXsltProcessorID (), rhs._getXsltProcessorID ()) &&
           EqualsHelper.equals (m_aTimeZone, rhs.m_aTimeZone);
  }

  @Override
  public int hashCode ()
  {
    return HashCodeGenerator.getDerived (super.hashCode ())
                            .append (m_bCacheSchematron)
                            .append (m_bValidateSVRL)
                            .append (m_sPrerequisiteXPath)
                            .append (m_aNamespaceContext)
                            .append (m_aCustomErrorDetails)
                            .append (m_sPhase)
                            .append (m_aParameters)
                            .append (_getXsltProcessorID ())
                            .append (m_aTimeZone)
                            .getHashCode ();
  }

  @Override
  public String toString ()
  {
    return ToStringGenerator.getDerived (super.toString ())
                            .append ("CacheSchematron", m_bCacheSchematron)
                            .append ("ValidateSVRL", m_bValidateSVRL)
                            .appendIfNotNull ("PrerequisiteXPath", m_sPrerequisiteXPath)
                            .appendIfNotNull ("NamespaceContext", m_aNamespaceContext)
                            .appendIfNotNull ("CustomErrorLevels", m_aCustomErrorDetails)
                            .appendIfNotNull ("Phase", m_sPhase)
                            .append ("Parameters", m_aParameters)
                            .appendIfNotNull ("XsltProcessorID", _getXsltProcessorID ())
                            .appendIfNotNull ("TimeZone", m_aTimeZone)
                            .getToString ();
  }
}
