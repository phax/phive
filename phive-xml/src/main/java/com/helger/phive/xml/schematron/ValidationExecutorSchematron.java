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
import javax.xml.xpath.XPathExpressionException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;

import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableCopy;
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
import com.helger.phive.api.execute.ValidationContext;
import com.helger.phive.api.executor.AbstractValidationExecutor;
import com.helger.phive.api.executor.IValidationExecutor;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.xml.prerequisite.XPathPrerequisite;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.schematron.AbstractSchematronResource;
import com.helger.schematron.api.xslt.processor.ISchematronXsltProcessor;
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
import com.helger.xml.serialize.write.XMLWriter;

/**
 * Implementation of {@link IValidationExecutor} for Schematron validation. Instances are immutable
 * and are created with {@link ValidationExecutorSchematronBuilder}.
 *
 * @author Philip Helger
 */
@Immutable
public class ValidationExecutorSchematron extends AbstractValidationExecutor <IValidationSourceXML> implements
                                          IValidationExecutorCacheSupport <IValidationSourceXML>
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
   * used as a custom parameter - use the phase of the {@link ValidationExecutorSchematronBuilder}
   * instead.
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
   * @see #getXsltProcessor()
   * @since 13.0.0
   */
  public static final String DEFAULT_XSLT_PROCESSOR_ID = SaxonXsltProcessor.ID;

  private static final Logger LOGGER = LoggerFactory.getLogger (ValidationExecutorSchematron.class);

  /**
   * The XSLT processor used if none is set. It is always passed explicitly to ph-schematron, as
   * phive has both Saxon and phoxtrot on the class path.
   */
  private static final ISchematronXsltProcessor DEFAULT_XSLT_PROCESSOR = new SaxonXsltProcessor ();

  private final XPathPrerequisite m_aPrerequisite;
  private final boolean m_bCacheSchematron;
  private final boolean m_bValidateSVRL;
  private final ICommonsMap <String, CustomErrorDetails> m_aCustomErrorDetails;
  private final String m_sPhase;
  private final ICommonsOrderedMap <String, String> m_aParameters;
  private final ISchematronXsltProcessor m_aXsltProcessor;
  private final ZoneId m_aTimeZone;
  private final MapBasedNamespaceContext m_aNamespaceContext;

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
      case EValidationType.SCHEMATRON_PURE_XPATH2, EValidationType.SCHEMATRON_PURE_XSLT1, EValidationType.SCHEMATRON_PURE_XSLT2, EValidationType.SCHEMATRON_PURE_XSLT3, EValidationType.SCHEMATRON_SCH_ISO_XSLT2, EValidationType.SCHEMATRON_SCHXSLT1_XSLT1, EValidationType.SCHEMATRON_SCHXSLT1_XSLT2, EValidationType.SCHEMATRON_SCHXSLT2_XSLT3, EValidationType.SCHEMATRON_XSLT1, EValidationType.SCHEMATRON_XSLT2, EValidationType.SCHEMATRON_XSLT3, EValidationType.SCHEMATRON_OIOUBL -> true;
      default -> false;
    };
  }

  /**
   * Constructor. Use {@link ValidationExecutorSchematronBuilder} to create instances. The namespace
   * context is taken from the prerequisite.
   *
   * @param aValidationArtefact
   *        The validation artefact. Its validation type must be supported (see
   *        {@link #isValidationTypeSupported(IValidationType)}). May not be <code>null</code>.
   * @param bStopValidationOnError
   *        <code>true</code> to stop the validation if this executor finds an error.
   * @param aPrerequisite
   *        An optional prerequisite. If it is not fulfilled by the document to be validated, the
   *        validation layer is not applicable. May be <code>null</code>.
   * @param bCacheSchematron
   *        <code>true</code> to cache the compiled Schematron.
   * @param bValidateSVRL
   *        <code>true</code> to validate the created SVRL against the SVRL XML Schema.
   * @param aCustomErrorDetails
   *        Custom error details from error ID to details, that override the error levels of the
   *        Schematron. May be <code>null</code>.
   * @param sPhase
   *        The Schematron phase to use. May be <code>null</code>. Only allowed if
   *        {@link #isPhaseSupported(IValidationType)}.
   * @param aParameters
   *        Custom XSLT parameters. May be <code>null</code>. Only allowed if
   *        {@link #isParameterSupported(IValidationType)}; the names {@link #PARAMETER_PHASE} and
   *        {@link #PARAMETER_LANG_CODE} are reserved.
   * @param aXsltProcessor
   *        The XSLT processor to use. May be <code>null</code> to use the one with the ID
   *        {@link #DEFAULT_XSLT_PROCESSOR_ID}. Only allowed if
   *        {@link #isXsltProcessorSupported(IValidationType)}.
   * @param aTimeZone
   *        The time zone of the current date and time. May be <code>null</code> to use the system
   *        default. Only allowed if {@link #isTimeZoneSupported(IValidationType)}.
   * @throws IllegalArgumentException
   *         if a setting is not supported by the validation type
   * @since 13.0.0
   * @deprecated Use {@link ValidationExecutorSchematronBuilder} instead.
   */
  @Deprecated (forRemoval = true, since = "13.0.1")
  protected ValidationExecutorSchematron (@NonNull final IValidationArtefact aValidationArtefact,
                                          final boolean bStopValidationOnError,
                                          @Nullable final XPathPrerequisite aPrerequisite,
                                          final boolean bCacheSchematron,
                                          final boolean bValidateSVRL,
                                          @Nullable final Map <String, ? extends CustomErrorDetails> aCustomErrorDetails,
                                          @Nullable final String sPhase,
                                          @Nullable final Map <String, String> aParameters,
                                          @Nullable final ISchematronXsltProcessor aXsltProcessor,
                                          @Nullable final ZoneId aTimeZone)
  {
    this (aValidationArtefact,
          bStopValidationOnError,
          aPrerequisite,
          bCacheSchematron,
          bValidateSVRL,
          aCustomErrorDetails,
          sPhase,
          aParameters,
          aXsltProcessor,
          aTimeZone,
          aPrerequisite == null ? null : aPrerequisite.getNamespaceContext ());
  }

  /**
   * Constructor. Use {@link ValidationExecutorSchematronBuilder} to create instances.
   *
   * @param aValidationArtefact
   *        The validation artefact. Its validation type must be supported (see
   *        {@link #isValidationTypeSupported(IValidationType)}). May not be <code>null</code>.
   * @param bStopValidationOnError
   *        <code>true</code> to stop the validation if this executor finds an error.
   * @param aPrerequisite
   *        An optional prerequisite. If it is not fulfilled by the document to be validated, the
   *        validation layer is not applicable. May be <code>null</code>.
   * @param bCacheSchematron
   *        <code>true</code> to cache the compiled Schematron.
   * @param bValidateSVRL
   *        <code>true</code> to validate the created SVRL against the SVRL XML Schema.
   * @param aCustomErrorDetails
   *        Custom error details from error ID to details, that override the error levels of the
   *        Schematron. May be <code>null</code>.
   * @param sPhase
   *        The Schematron phase to use. May be <code>null</code>. Only allowed if
   *        {@link #isPhaseSupported(IValidationType)}.
   * @param aParameters
   *        Custom XSLT parameters. May be <code>null</code>. Only allowed if
   *        {@link #isParameterSupported(IValidationType)}; the names {@link #PARAMETER_PHASE} and
   *        {@link #PARAMETER_LANG_CODE} are reserved.
   * @param aXsltProcessor
   *        The XSLT processor to use. May be <code>null</code> to use the one with the ID
   *        {@link #DEFAULT_XSLT_PROCESSOR_ID}. Only allowed if
   *        {@link #isXsltProcessorSupported(IValidationType)}.
   * @param aTimeZone
   *        The time zone of the current date and time. May be <code>null</code> to use the system
   *        default. Only allowed if {@link #isTimeZoneSupported(IValidationType)}.
   * @param aNamespaceContext
   *        The namespace context the executor was configured with. It is kept, so that it is
   *        available when deriving a new executor via
   *        {@link ValidationExecutorSchematronBuilder#ValidationExecutorSchematronBuilder(ValidationExecutorSchematron)}.
   *        A copy is stored. May be <code>null</code>.
   * @throws IllegalArgumentException
   *         if a setting is not supported by the validation type
   * @since 13.0.1
   */
  protected ValidationExecutorSchematron (@NonNull final IValidationArtefact aValidationArtefact,
                                          final boolean bStopValidationOnError,
                                          @Nullable final XPathPrerequisite aPrerequisite,
                                          final boolean bCacheSchematron,
                                          final boolean bValidateSVRL,
                                          @Nullable final Map <String, ? extends CustomErrorDetails> aCustomErrorDetails,
                                          @Nullable final String sPhase,
                                          @Nullable final Map <String, String> aParameters,
                                          @Nullable final ISchematronXsltProcessor aXsltProcessor,
                                          @Nullable final ZoneId aTimeZone,
                                          @Nullable final IIterableNamespaceContext aNamespaceContext)
  {
    super (aValidationArtefact, bStopValidationOnError);
    final IValidationType aVT = aValidationArtefact.getValidationType ();
    ValueEnforcer.isTrue (() -> isValidationTypeSupported (aVT),
                          () -> "The validation type " + aVT + " is not supported by this executor");
    ValueEnforcer.isTrue (() -> sPhase == null || isPhaseSupported (aVT),
                          () -> "The validation type " + aVT + " does not support a Schematron phase");
    if (aParameters != null && !aParameters.isEmpty ())
    {
      ValueEnforcer.isTrue (() -> isParameterSupported (aVT),
                            () -> "The validation type " + aVT + " does not support XSLT parameters");
      for (final Map.Entry <String, String> aEntry : aParameters.entrySet ())
      {
        final String sName = aEntry.getKey ();
        ValueEnforcer.notEmpty (sName, "ParameterName");
        ValueEnforcer.isFalse (() -> PARAMETER_PHASE.equals (sName) || PARAMETER_LANG_CODE.equals (sName),
                               () -> "The parameter name '" + sName + "' is reserved");
        ValueEnforcer.notNull (aEntry.getValue (), "ParameterValue");
      }
    }
    ValueEnforcer.isTrue (() -> aXsltProcessor == null || isXsltProcessorSupported (aVT),
                          () -> "The validation type " + aVT + " does not support the selection of the XSLT processor");
    ValueEnforcer.isTrue (() -> aTimeZone == null || isTimeZoneSupported (aVT),
                          () -> "The validation type " + aVT + " does not support setting the time zone");

    m_aPrerequisite = aPrerequisite;
    m_bCacheSchematron = bCacheSchematron;
    m_bValidateSVRL = bValidateSVRL;
    m_aCustomErrorDetails = new CommonsHashMap <> (aCustomErrorDetails);
    m_sPhase = sPhase;
    m_aParameters = new CommonsLinkedHashMap <> (aParameters);
    m_aXsltProcessor = aXsltProcessor;
    m_aTimeZone = aTimeZone;
    m_aNamespaceContext = aNamespaceContext == null ? null : new MapBasedNamespaceContext (aNamespaceContext);
  }

  /**
   * @return The optional prerequisite, that needs to be fulfilled before the Schematron is applied.
   *         May be <code>null</code>.
   * @since 13.0.0
   */
  @Nullable
  public final XPathPrerequisite getPrerequisite ()
  {
    return m_aPrerequisite;
  }

  public final boolean isCacheArtefact ()
  {
    return m_bCacheSchematron;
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
   * Check if the provided validation type supports the selection of a Schematron phase. This is the
   * case for all types that work on a Schematron (and not on a prebuilt XSLT).
   *
   * @param aValidationType
   *        The validation type to check. May not be <code>null</code>.
   * @return <code>true</code> if a phase can be set, <code>false</code> if not.
   * @see #getPhase()
   * @since 12.5.0
   */
  public static boolean isPhaseSupported (@NonNull final IValidationType aValidationType)
  {
    return switch (aValidationType)
    {
      case EValidationType.SCHEMATRON_PURE_XPATH2, EValidationType.SCHEMATRON_PURE_XSLT1, EValidationType.SCHEMATRON_PURE_XSLT2, EValidationType.SCHEMATRON_PURE_XSLT3, EValidationType.SCHEMATRON_SCH_ISO_XSLT2, EValidationType.SCHEMATRON_SCHXSLT1_XSLT1, EValidationType.SCHEMATRON_SCHXSLT1_XSLT2, EValidationType.SCHEMATRON_SCHXSLT2_XSLT3 -> true;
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
   * @see #getAllParameters()
   * @since 12.5.0
   */
  public static boolean isParameterSupported (@NonNull final IValidationType aValidationType)
  {
    return switch (aValidationType)
    {
      case EValidationType.SCHEMATRON_SCH_ISO_XSLT2, EValidationType.SCHEMATRON_SCHXSLT1_XSLT1, EValidationType.SCHEMATRON_SCHXSLT1_XSLT2, EValidationType.SCHEMATRON_SCHXSLT2_XSLT3, EValidationType.SCHEMATRON_XSLT1, EValidationType.SCHEMATRON_XSLT2, EValidationType.SCHEMATRON_XSLT3, EValidationType.SCHEMATRON_OIOUBL -> true;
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
   * @see #getXsltProcessor()
   * @since 13.0.0
   */
  public static boolean isXsltProcessorSupported (@NonNull final IValidationType aValidationType)
  {
    return switch (aValidationType)
    {
      case EValidationType.SCHEMATRON_PURE_XSLT1, EValidationType.SCHEMATRON_PURE_XSLT2, EValidationType.SCHEMATRON_PURE_XSLT3, EValidationType.SCHEMATRON_SCH_ISO_XSLT2, EValidationType.SCHEMATRON_SCHXSLT1_XSLT1, EValidationType.SCHEMATRON_SCHXSLT1_XSLT2, EValidationType.SCHEMATRON_SCHXSLT2_XSLT3, EValidationType.SCHEMATRON_XSLT1, EValidationType.SCHEMATRON_XSLT2, EValidationType.SCHEMATRON_XSLT3, EValidationType.SCHEMATRON_OIOUBL -> true;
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
   * @see #getTimeZone()
   * @since 13.0.0
   */
  public static boolean isTimeZoneSupported (@NonNull final IValidationType aValidationType)
  {
    return switch (aValidationType)
    {
      case EValidationType.SCHEMATRON_PURE_XSLT1, EValidationType.SCHEMATRON_PURE_XSLT2, EValidationType.SCHEMATRON_PURE_XSLT3, EValidationType.SCHEMATRON_SCH_ISO_XSLT2, EValidationType.SCHEMATRON_SCHXSLT1_XSLT1, EValidationType.SCHEMATRON_SCHXSLT1_XSLT2, EValidationType.SCHEMATRON_SCHXSLT2_XSLT3, EValidationType.SCHEMATRON_XSLT1, EValidationType.SCHEMATRON_XSLT2, EValidationType.SCHEMATRON_XSLT3, EValidationType.SCHEMATRON_OIOUBL -> true;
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

  public void ensureItemIsInCache ()
  {
    if (m_bCacheSchematron)
    {
      final AbstractSchematronResource aRes = _createSchematronResource (null, null, new ErrorList (), true, x -> {});
      aRes.isValidSchematron ();
      if (LOGGER.isDebugEnabled ())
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
    return m_aCustomErrorDetails.getClone ();
  }

  /**
   * Get the clock to be used for the current date and time. The instant comes from the clock of the
   * validation context (if any), the time zone from this executor (if any).
   *
   * @param aContextClock
   *        The clock of the validation context. May be <code>null</code>.
   * @return <code>null</code> if neither a context clock nor a time zone is present.
   */
  @Nullable
  private Clock _getEffectiveClock (@Nullable final Clock aContextClock)
  {
    if (m_aTimeZone != null)
      return aContextClock != null ? aContextClock.withZone (m_aTimeZone) : Clock.system (m_aTimeZone);
    return aContextClock;
  }

  @NonNull
  private AbstractSchematronResource _createSchematronResource (@Nullable final Locale aLocale,
                                                                @Nullable final Clock aContextClock,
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
    final Clock aClock = _getEffectiveClock (aContextClock);

    final IValidationType aVT = aArtefact.getValidationType ();
    return switch (aVT)
    {
      case EValidationType.SCHEMATRON_PURE_XPATH2 -> SchematronResourceCreators.Pure.create (aSCHRes,
                                                                                             aErrorList,
                                                                                             m_sPhase,
                                                                                             bUseCache);
      case EValidationType.SCHEMATRON_PURE_XSLT1, EValidationType.SCHEMATRON_PURE_XSLT2, EValidationType.SCHEMATRON_PURE_XSLT3 -> SchematronResourceCreators.PureXslt.create (aSCHRes,
                                                                                                                                                                              aErrorList,
                                                                                                                                                                              aVT.getXsltVersion (),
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
      case EValidationType.SCHEMATRON_XSLT1, EValidationType.SCHEMATRON_XSLT2, EValidationType.SCHEMATRON_XSLT3 -> SchematronResourceCreators.XSLT.create (aSCHRes,
                                                                                                                                                           aErrorList,
                                                                                                                                                           aVT.getXsltVersion (),
                                                                                                                                                           m_aParameters,
                                                                                                                                                           aXsltProcessor,
                                                                                                                                                           aClock,
                                                                                                                                                           bUseCache);
      case EValidationType.SCHEMATRON_OIOUBL ->
      {
        // Special output layout
        aSpecialOutputHdl.accept (ESchematronOutput.OIOUBL);
        // The XSLT version of OIOUBL is not defined, so it is not checked
        yield SchematronResourceCreators.XSLT.create (aSCHRes,
                                                      aErrorList,
                                                      aVT.getXsltVersion (),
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
   * instead of navigating the wrapped DOM. With the wrapped DOM every sibling axis step is linear
   * in the number of siblings, which makes rules over large documents quadratic. Other XSLT
   * processors (like phoxtrot, that copies every DOM into its own tree) and the pure XPath engine
   * treat it like a regular {@link DOMSource}.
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
                                           @NonNull final ValidationContext aContext)
  {
    ValueEnforcer.notNull (aSource, "Source");

    final IValidationArtefact aArtefact = getValidationArtefact ();

    final StopWatch aSW = StopWatch.createdStarted ();

    if (m_aPrerequisite != null)
    {
      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Using Schematron prerequisite path '" + m_aPrerequisite.getXPath () + "'");

      // In this case the Node needs to be resolved
      final Node aNode = aSource.getNode ();
      if (aNode == null)
      {
        final ErrorList aErrorList = new ErrorList (SingleError.builderFatalError ()
                                                               .errorLocation (new SimpleLocation (aArtefact.getRuleResourcePath ()))
                                                               .errorText ("The document to be validated is not an XML document")
                                                               .build ());
        return createValidationResult (aErrorList, aContext, aSW.stopAndGetDuration ());
      }

      // Check if the artefact can be applied on the given document by
      // checking the prerequisite XPath
      try
      {
        if (!m_aPrerequisite.isFulfilled (aNode))
        {
          LOGGER.info ("Ignoring validation artefact " +
                       aArtefact.getRuleResourcePath () +
                       " because the prerequisite XPath expression '" +
                       m_aPrerequisite.getXPath () +
                       "' is not fulfilled.");
          return ValidationResult.createNotApplicableResult (aArtefact, aSW.stopAndGetDuration ());
        }
      }
      catch (final XPathExpressionException | IllegalArgumentException ex)
      {
        // Catch errors in prerequisite XPaths - most likely because of
        // missing namespace prefixes...
        final String sErrorMsg = "Failed to verify if validation artefact " +
                                 aArtefact.getRuleResourcePath () +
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
    // No prerequisite or prerequisite matched
    final ErrorList aErrorList = new ErrorList ();
    final Wrapper <ESchematronOutput> aOutput = new Wrapper <> (ESchematronOutput.SVRL);
    final AbstractSchematronResource aSCH = _createSchematronResource (aContext.locale (),
                                                                       aContext.clock (),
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
    if (m_aCustomErrorDetails.isNotEmpty () && aErrorList.isNotEmpty ())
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
    return createValidationResult (aErrorList, aContext, aSW.stopAndGetDuration ());
  }

  @NonNull
  private String _getEffectiveXsltProcessorID ()
  {
    // null and the default processor behave identical
    return _getEffectiveXsltProcessor ().getID ();
  }

  @NonNull
  public ValidationExecutorSchematron getWithStopValidationOnError (final boolean bStopValidationOnError)
  {
    if (bStopValidationOnError == isStopValidationOnError ())
      return this;
    return new ValidationExecutorSchematronBuilder (this).stopValidationOnError (bStopValidationOnError).build ();
  }

  @NonNull
  public ValidationExecutorSchematron getWithCacheArtefact (final boolean bCacheArtefact)
  {
    if (bCacheArtefact == m_bCacheSchematron)
      return this;
    return new ValidationExecutorSchematronBuilder (this).cacheSchematron (bCacheArtefact).build ();
  }

  /**
   * Get a variant of this executor with additional custom error details. Existing custom error
   * details with the same error ID are overwritten.
   *
   * @param aCustomErrorDetails
   *        The map from error ID (the Schematron assertion ID) to the error details to use. May be
   *        <code>null</code>.
   * @return This object if nothing is to be added, a new executor otherwise. Never
   *         <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  public ValidationExecutorSchematron getWithCustomErrorDetails (@Nullable final Map <String, ? extends CustomErrorDetails> aCustomErrorDetails)
  {
    if (aCustomErrorDetails == null || aCustomErrorDetails.isEmpty ())
      return this;
    return new ValidationExecutorSchematronBuilder (this).customErrorDetails (aCustomErrorDetails).build ();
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
           EqualsHelper.equals (m_aPrerequisite, rhs.m_aPrerequisite) &&
           m_aCustomErrorDetails.equals (rhs.m_aCustomErrorDetails) &&
           EqualsHelper.equals (m_sPhase, rhs.m_sPhase) &&
           m_aParameters.equals (rhs.m_aParameters) &&
           EqualsHelper.equals (_getEffectiveXsltProcessorID (), rhs._getEffectiveXsltProcessorID ()) &&
           EqualsHelper.equals (m_aTimeZone, rhs.m_aTimeZone) &&
           EqualsHelper.equals (m_aNamespaceContext, rhs.m_aNamespaceContext);
  }

  @Override
  public int hashCode ()
  {
    return HashCodeGenerator.getDerived (super.hashCode ())
                            .append (m_bCacheSchematron)
                            .append (m_bValidateSVRL)
                            .append (m_aPrerequisite)
                            .append (m_aCustomErrorDetails)
                            .append (m_sPhase)
                            .append (m_aParameters)
                            .append (_getEffectiveXsltProcessorID ())
                            .append (m_aTimeZone)
                            .append (m_aNamespaceContext)
                            .getHashCode ();
  }

  @Override
  public String toString ()
  {
    return ToStringGenerator.getDerived (super.toString ())
                            .append ("CacheSchematron", m_bCacheSchematron)
                            .append ("ValidateSVRL", m_bValidateSVRL)
                            .appendIfNotNull ("Prerequisite", m_aPrerequisite)
                            .append ("CustomErrorDetails", m_aCustomErrorDetails)
                            .appendIfNotNull ("Phase", m_sPhase)
                            .append ("Parameters", m_aParameters)
                            .appendIfNotNull ("XsltProcessorID", _getEffectiveXsltProcessorID ())
                            .appendIfNotNull ("TimeZone", m_aTimeZone)
                            .appendIfNotNull ("NamespaceContext", m_aNamespaceContext)
                            .getToString ();
  }
}
