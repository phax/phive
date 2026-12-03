/*
 * Copyright (C) 2023-2026 Philip Helger (www.helger.com)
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
package com.helger.phive.ves.engine.load;

import java.time.DateTimeException;
import java.time.ZoneId;
import java.util.List;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.base.string.StringImplode;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.collection.commons.CommonsHashSet;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsSet;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.repo.IRepoStorageBase;
import com.helger.diver.repo.IRepoStorageReadItem;
import com.helger.diver.repo.RepoStorageKey;
import com.helger.diver.repo.RepoStorageReadableResource;
import com.helger.io.resource.IReadableResource;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.IValidationType;
import com.helger.phive.api.executor.IValidationExecutor;
import com.helger.phive.ves.v10.VesCustomErrorType;
import com.helger.phive.ves.v10.VesInputType;
import com.helger.phive.ves.v10.VesOptionType;
import com.helger.phive.ves.v10.VesOutputType;
import com.helger.phive.ves.v10.VesSchematronType;
import com.helger.phive.ves.v10.VesXmlPartialType;
import com.helger.phive.ves.v10.VesXmlPreconditionType;
import com.helger.phive.xml.partial.PartialContext;
import com.helger.phive.xml.partial.ValidationExecutorPartial;
import com.helger.phive.xml.prerequisite.XPathPrerequisite;
import com.helger.phive.xml.schematron.CustomErrorDetails;
import com.helger.phive.xml.schematron.ValidationExecutorSchematron;
import com.helger.phive.xml.schematron.ValidationExecutorSchematronBuilder;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.schematron.ESchematronEngine;
import com.helger.schematron.EXsltVersion;
import com.helger.schematron.api.xslt.processor.ISchematronXsltProcessor;
import com.helger.schematron.api.xslt.processor.SchematronXsltProcessorRegistry;
import com.helger.schematron.xslt.XsltStylesheetVersionHelper;
import com.helger.xml.namespace.MapBasedNamespaceContext;

/**
 * The default implementation of {@link IVESLoaderSchematron} for Schematron validation.
 *
 * @author Philip Helger
 */
public class DefaultVESLoaderSchematron implements IVESLoaderSchematron
{
  public static final String RESOURCE_TYPE_SCH = "sch";
  public static final String FILE_EXT_SCH = '.' + RESOURCE_TYPE_SCH;
  public static final String RESOURCE_TYPE_XSLT = "xslt";
  public static final String FILE_EXT_XSLT = '.' + RESOURCE_TYPE_XSLT;

  /**
   * The ID of the Saxon XSLT processor.
   *
   * @since 12.5.0
   */
  public static final String XSLT_PROCESSOR_SAXON = "saxon";
  /**
   * The ID of the phoxtrot XSLT processor.
   *
   * @since 12.5.0
   */
  public static final String XSLT_PROCESSOR_PHOXTROT = "phoxtrot";
  /**
   * The XSLT processor used if a VES does not define one.
   *
   * @since 12.5.0
   */
  public static final String DEFAULT_XSLT_PROCESSOR = ValidationExecutorSchematron.DEFAULT_XSLT_PROCESSOR_ID;

  private static final Logger LOGGER = LoggerFactory.getLogger (DefaultVESLoaderSchematron.class);

  /** The Schematron engines supported for the resource type {@link #RESOURCE_TYPE_SCH} */
  private static final ICommonsList <ESchematronEngine> SUPPORTED_SCH_ENGINES = new CommonsArrayList <> (ESchematronEngine.PURE_XPATH,
                                                                                                        ESchematronEngine.PURE_XSLT,
                                                                                                        ESchematronEngine.ISO_SCHEMATRON,
                                                                                                        ESchematronEngine.SCHXSLT1_XSLT1,
                                                                                                        ESchematronEngine.SCHXSLT1,
                                                                                                        ESchematronEngine.SCHXSLT2);

  /**
   * Apply the XSLT processor requested by a Schematron onto the executor. If none is requested,
   * {@link #DEFAULT_XSLT_PROCESSOR} is used. All XSLT processors on the class path (see
   * {@link SchematronXsltProcessorRegistry}) are supported.
   *
   * @param aExecutor
   *        The Schematron executor to modify. May not be <code>null</code>.
   * @param sXsltProcessor
   *        The requested XSLT processor ID. May be <code>null</code>.
   * @param bXsltProcessorSelectable
   *        <code>true</code> if the Schematron is executed via XSLT and the XSLT processor can be
   *        selected.
   * @param sContext
   *        The engine or resource type description used in error messages. May not be
   *        <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>true</code> if the XSLT processor is supported, <code>false</code> if an error
   *         was added.
   */
  private static boolean _applyXsltProcessor (@NonNull final ValidationExecutorSchematronBuilder aBuilder,
                                              @Nullable final String sXsltProcessor,
                                              final boolean bXsltProcessorSelectable,
                                              @NonNull final String sContext,
                                              @NonNull final ErrorList aErrorList)
  {
    if (sXsltProcessor == null)
    {
      // Use the default
      return true;
    }

    final String sError;
    if (!bXsltProcessorSelectable)
      sError = "The XSLT processor '" + sXsltProcessor + "' cannot be used for " + sContext;
    else
    {
      final ISchematronXsltProcessor aXsltProcessor = SchematronXsltProcessorRegistry.getProcessorOfID (sXsltProcessor);
      if (aXsltProcessor != null)
      {
        aBuilder.xsltProcessor (aXsltProcessor);
        sError = null;
      }
      else
        sError = "The XSLT processor '" +
                 sXsltProcessor +
                 "' is unknown. Supported IDs are: " +
                 StringImplode.imploder ()
                              .source (SchematronXsltProcessorRegistry.getAllProcessors (), x -> "'" + x.getID () + "'")
                              .separator (", ")
                              .build ();
    }
    if (sError == null)
      return true;

    aErrorList.add (SingleError.builderError ().errorFieldName ("xsltProcessor").errorText (sError).build ());
    return false;
  }

  /**
   * Determine the validation type of a prebuilt XSLT from the XSLT version that the stylesheet
   * declares.
   *
   * @param aXSLTRes
   *        The prebuilt XSLT. May not be <code>null</code>.
   * @param sXsltProcessor
   *        The requested XSLT processor ID. May be <code>null</code> for the default.
   * @param sContext
   *        The resource type description used in error messages. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return The validation type or <code>null</code> if an error was added.
   */
  @Nullable
  private static EValidationType _getPrebuiltXsltValidationType (@NonNull final IReadableResource aXSLTRes,
                                                                 @Nullable final String sXsltProcessor,
                                                                 @NonNull final String sContext,
                                                                 @NonNull final ErrorList aErrorList)
  {
    final String sDeclaredVersion = XsltStylesheetVersionHelper.getDeclaredVersion (aXSLTRes);
    final EXsltVersion eXsltVersion = XsltStylesheetVersionHelper.getXsltVersionOfDeclaredVersion (sDeclaredVersion);
    if (eXsltVersion == null)
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorFieldName (aXSLTRes.getPath ())
                                 .errorText (sDeclaredVersion == null ? "The XSLT of " +
                                                                        sContext +
                                                                        " declares no XSLT version or cannot be read"
                                                                      : "The XSLT of " +
                                                                        sContext +
                                                                        " declares the unsupported XSLT version '" +
                                                                        sDeclaredVersion +
                                                                        "'")
                                 .build ());
      return null;
    }

    // The XSLT processor must be able to run it (an unknown processor is reported elsewhere)
    final ISchematronXsltProcessor aXsltProcessor = SchematronXsltProcessorRegistry.getProcessorOfID (sXsltProcessor != null ? sXsltProcessor
                                                                                                                             : DEFAULT_XSLT_PROCESSOR);
    if (aXsltProcessor != null && !aXsltProcessor.isXsltVersionSupported (eXsltVersion))
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorFieldName (aXSLTRes.getPath ())
                                 .errorText ("The XSLT of " +
                                             sContext +
                                             " declares XSLT " +
                                             eXsltVersion.getID () +
                                             ", but the XSLT processor '" +
                                             aXsltProcessor.getID () +
                                             "' supports at most XSLT " +
                                             aXsltProcessor.getMaxSupportedXsltVersion ().getID ())
                                 .build ());
      return null;
    }

    return switch (eXsltVersion)
    {
      case XSLT_1_0 -> EValidationType.SCHEMATRON_XSLT1;
      case XSLT_2_0 -> EValidationType.SCHEMATRON_XSLT2;
      case XSLT_3_0 -> EValidationType.SCHEMATRON_XSLT3;
    };
  }

  /**
   * Apply the time zone requested by a Schematron onto the executor. If none is requested, the
   * default time zone of the system is used.
   *
   * @param aExecutor
   *        The Schematron executor to modify. May not be <code>null</code>.
   * @param sTimeZone
   *        The requested time zone ID. May be <code>null</code>.
   * @param sContext
   *        The engine or resource type description used in error messages. May not be
   *        <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>true</code> if the time zone is supported, <code>false</code> if an error was
   *         added.
   */
  private static boolean _applyTimeZone (@NonNull final ValidationExecutorSchematronBuilder aBuilder,
                                         @NonNull final IValidationType aVT,
                                         @Nullable final String sTimeZone,
                                         @NonNull final String sContext,
                                         @NonNull final ErrorList aErrorList)
  {
    if (sTimeZone == null)
    {
      // Use the default
      return true;
    }

    final String sError;
    if (!ValidationExecutorSchematron.isTimeZoneSupported (aVT))
      sError = "The time zone '" + sTimeZone + "' cannot be used for " + sContext;
    else
    {
      ZoneId aTimeZone = null;
      try
      {
        aTimeZone = ZoneId.of (sTimeZone);
      }
      catch (final DateTimeException ex)
      {
        // Invalid format or unknown region
      }
      if (aTimeZone != null)
      {
        aBuilder.timeZone (aTimeZone);
        sError = null;
      }
      else
        sError = "The time zone '" + sTimeZone + "' is unknown";
    }
    if (sError == null)
      return true;

    aErrorList.add (SingleError.builderError ().errorFieldName ("timeZone").errorText (sError).build ());
    return false;
  }

  /**
   * Apply the input options of a Schematron onto the executor. The option {@value
   * ValidationExecutorSchematron#PARAMETER_PHASE} selects the Schematron phase, the option {@value
   * ValidationExecutorSchematron#PARAMETER_LANG_CODE} is reserved and all other options are passed
   * as XSLT parameters.
   *
   * @param aExecutor
   *        The Schematron executor to modify. May not be <code>null</code>.
   * @param aInput
   *        The input options to apply. May not be <code>null</code>.
   * @param sContext
   *        The engine or resource type description used in error messages. May not be
   *        <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>true</code> if all options were applied, <code>false</code> if at least one error
   *         occurred.
   */
  private static boolean _applyInputOptions (@NonNull final ValidationExecutorSchematronBuilder aBuilder,
                                             @NonNull final IValidationType aVT,
                                             @NonNull final VesInputType aInput,
                                             @NonNull final String sContext,
                                             @NonNull final ErrorList aErrorList)
  {
    final ICommonsSet <String> aUsedNames = new CommonsHashSet <> ();
    boolean bSuccess = true;
    for (final VesOptionType aOption : aInput.getOption ())
    {
      final String sName = aOption.getName ();
      final String sValue = aOption.getValue ();
      final String sError;
      if (StringHelper.isEmpty (sName))
        sError = "A Schematron input option must have a name";
      else
        if (!aUsedNames.add (sName))
          sError = "The Schematron input option '" + sName + "' is contained more than once";
        else
          if (ValidationExecutorSchematron.PARAMETER_PHASE.equals (sName))
          {
            if (ValidationExecutorSchematron.isPhaseSupported (aVT))
            {
              aBuilder.phase (sValue);
              sError = null;
            }
            else
              sError = "The Schematron input option '" + sName + "' is not supported for " + sContext;
          }
          else
            if (ValidationExecutorSchematron.PARAMETER_LANG_CODE.equals (sName))
              sError = "The Schematron input option '" +
                       sName +
                       "' is reserved, because it is derived from the locale of the validation";
            else
              if (ValidationExecutorSchematron.isParameterSupported (aVT))
              {
                aBuilder.parameter (sName, sValue);
                sError = null;
              }
              else
                sError = "The Schematron input option '" +
                         sName +
                         "' is not supported for " +
                         sContext +
                         ". Only the option '" +
                         ValidationExecutorSchematron.PARAMETER_PHASE +
                         "' is supported";
      if (sError != null)
      {
        aErrorList.add (SingleError.builderError ().errorText (sError).build ());
        bSuccess = false;
      }
    }
    return bSuccess;
  }

  /**
   * Wrap the provided Schematron executor so that it is only applied on the parts of the document
   * selected by the VES "partial" element. An optional precondition is evaluated on the complete
   * document.
   *
   * @param aExecutorSCH
   *        The fully configured Schematron executor to wrap. May not be <code>null</code>.
   * @param aPartial
   *        The VES partial definition. May not be <code>null</code>.
   * @param aPrecondition
   *        The optional VES precondition. May be <code>null</code>.
   * @param aNSCtx
   *        The namespace context of the Schematron, used to compile the XPath expressions. May not
   *        be <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if the definition is invalid
   */
  @Nullable
  private static ValidationExecutorPartial _createPartialExecutor (@NonNull final ValidationExecutorSchematron aExecutorSCH,
                                                                   @NonNull final VesXmlPartialType aPartial,
                                                                   @Nullable final VesXmlPreconditionType aPrecondition,
                                                                   @NonNull final MapBasedNamespaceContext aNSCtx,
                                                                   @NonNull final ErrorList aErrorList)
  {
    final PartialContext aPartialContext = VESLoaderHelper.internalCreatePartialContext (aPartial, aNSCtx, aErrorList);
    if (aPartialContext == null)
      return null;

    // The precondition is evaluated on the complete document
    XPathPrerequisite aPrerequisite = null;
    if (aPrecondition != null)
    {
      aPrerequisite = VESLoaderHelper.internalCreatePrerequisite (aPrecondition, aNSCtx, aErrorList);
      if (aPrerequisite == null)
        return null;
    }

    return new ValidationExecutorPartial (aExecutorSCH, aPartialContext, aPrerequisite);
  }

  @NonNull
  public ICommonsList <IValidationExecutor <IValidationSourceXML>> loadSchematrons (@NonNull final IRepoStorageBase aRepo,
                                                                                    @NonNull final List <VesSchematronType> aSCHList,
                                                                                    final LoadedVES.@Nullable RequiredVES aLoadingRequiredVES,
                                                                                    @NonNull final ErrorList aErrorList,
                                                                                    @NonNull final IVESResourceLoader aResourceLoader)
  {
    ValueEnforcer.notNull (aRepo, "Repo");
    ValueEnforcer.notEmptyNoNullValue (aSCHList, "SCHList");
    ValueEnforcer.notNull (aErrorList, "ErrorList");
    ValueEnforcer.notNull (aResourceLoader, "AsyncLoader");

    final ICommonsList <IValidationExecutor <IValidationSourceXML>> ret = new CommonsArrayList <> ();

    for (final VesSchematronType aSCH : aSCHList)
    {
      final RepoStorageKey aSCHKey = VESLoaderHelper.createRepoStorageKey (aSCH.getResource (), aErrorList);
      if (aSCHKey == null)
        continue;

      // Read referenced Item
      final IRepoStorageReadItem aSCHItem = aRepo.read (aSCHKey);
      if (aSCHItem == null)
      {
        aErrorList.add (SingleError.builderError ()
                                   .errorFieldName (aSCHKey.getPath ())
                                   .errorText ("Failed to load Schematron artifact from repository")
                                   .build ());
        continue;
      }

      // Readable resource from repository content
      final IReadableResource aRepoRes = new RepoStorageReadableResource (aSCHKey, aSCHItem.getContent ());

      // Resolve Namespace Context
      final MapBasedNamespaceContext aNSCtx = new MapBasedNamespaceContext ();
      if (!VESLoaderHelper.internalWrapNamespaceList (aSCH.getNamespaces (), aNSCtx, aErrorList))
        continue;

      // All settings are collected in the builder, the executor is immutable
      final ValidationExecutorSchematronBuilder aBuilder = new ValidationExecutorSchematronBuilder ().resource (aRepoRes)
                                                                                                    .namespaceContext (aNSCtx);
      final EValidationType eVT;
      final String sResourceType = aSCH.getResource ().getType ();
      switch (sResourceType)
      {
        case RESOURCE_TYPE_SCH:
        {
          // Resolve Schematron Engine
          final String sEngine = aSCH.getEngine ();
          final ESchematronEngine eEngine = ESchematronEngine.getFromIDOrNull (sEngine);
          if (eEngine == null)
          {
            aErrorList.add (SingleError.builderError ()
                                       .errorText ("Schematron engine '" +
                                                   sEngine +
                                                   "' is unknown. Supported IDs are: " +
                                                   StringImplode.imploder ()
                                                                .source (SUPPORTED_SCH_ENGINES,
                                                                         x -> "'" + x.getID () + "'")
                                                                .separator (", ")
                                                                .build ())
                                       .build ());
            continue;
          }
          if (!eEngine.getID ().equals (sEngine))
          {
            // Only the canonical IDs are accepted, as the aliases are defined by ph-schematron and
            // may change between its versions
            aErrorList.add (SingleError.builderError ()
                                       .errorText ("Schematron engine '" +
                                                   sEngine +
                                                   "' is an alias, which is not supported. Use the ID '" +
                                                   eEngine.getID () +
                                                   "' instead.")
                                       .build ());
            continue;
          }

          eVT = switch (eEngine)
          {
            case PURE_XPATH -> EValidationType.SCHEMATRON_PURE_XPATH2;
            case PURE_XSLT -> EValidationType.SCHEMATRON_PURE_XSLT3;
            case ISO_SCHEMATRON -> EValidationType.SCHEMATRON_SCH_ISO_XSLT2;
            case SCHXSLT1_XSLT1 -> EValidationType.SCHEMATRON_SCHXSLT1_XSLT1;
            case SCHXSLT1 -> EValidationType.SCHEMATRON_SCHXSLT1_XSLT2;
            case SCHXSLT2 -> EValidationType.SCHEMATRON_SCHXSLT2_XSLT3;
            default -> null;
          };
          if (eVT == null)
          {
            // Known to ph-schematron but not supported here ("xslt")
            aErrorList.add (SingleError.builderError ()
                                       .errorText ("Schematron engine '" +
                                                   sEngine +
                                                   "' is not supported for Schematron resource type '" +
                                                   sResourceType +
                                                   "'. Supported IDs are: " +
                                                   StringImplode.imploder ()
                                                                .source (SUPPORTED_SCH_ENGINES,
                                                                         x -> "'" + x.getID () + "'")
                                                                .separator (", ")
                                                                .build () +
                                                   ". Use the resource type '" +
                                                   RESOURCE_TYPE_XSLT +
                                                   "' for prebuilt XSLT files.")
                                       .build ());
            continue;
          }

          aBuilder.validationType (eVT);
          if (!_applyXsltProcessor (aBuilder,
                                    aSCH.getXsltProcessor (),
                                    eEngine.isXsltProcessorSelectable (),
                                    "Schematron engine '" + sEngine + "'",
                                    aErrorList))
            continue;
          break;
        }
        case RESOURCE_TYPE_XSLT:
        {
          // Indicate a potential error
          if (StringHelper.isNotEmpty (aSCH.getEngine ()))
          {
            aErrorList.add (SingleError.builderWarn ()
                                       .errorText ("Schematron resource type '" +
                                                   sResourceType +
                                                   "' does not support the 'engine' element")
                                       .build ());
          }

          // The validation type follows the XSLT version declared by the stylesheet
          eVT = _getPrebuiltXsltValidationType (aRepoRes,
                                                aSCH.getXsltProcessor (),
                                                "Schematron resource type '" + sResourceType + "'",
                                                aErrorList);
          if (eVT == null)
            continue;
          aBuilder.validationType (eVT);

          if (!_applyXsltProcessor (aBuilder,
                                    aSCH.getXsltProcessor (),
                                    true,
                                    "Schematron resource type '" + sResourceType + "'",
                                    aErrorList))
            continue;
          break;
        }
        default:
        {
          aErrorList.add (SingleError.builderError ()
                                     .errorText ("Unsupported Schematron resource type '" + sResourceType + "' found")
                                     .build ());
          continue;
        }
      }

      final String sContext = RESOURCE_TYPE_SCH.equals (sResourceType) ? "Schematron engine '" +
                                                                         aSCH.getEngine () +
                                                                         "'"
                                                                       : "Schematron resource type '" +
                                                                         sResourceType +
                                                                         "'";

      // Optional time zone of the current date and time
      if (!_applyTimeZone (aBuilder, eVT, aSCH.getTimeZone (), sContext, aErrorList))
        continue;

      // Optional input options (phase and XSLT parameters)
      final VesInputType aInput = aSCH.getInput ();
      if (aInput != null)
      {
        if (!_applyInputOptions (aBuilder, eVT, aInput, sContext, aErrorList))
          continue;
      }

      // A precondition without partial is evaluated by the Schematron executor itself
      if (aSCH.getPrecondition () != null && aSCH.getPartial () == null)
      {
        final XPathPrerequisite aPrerequisite = VESLoaderHelper.internalCreatePrerequisite (aSCH.getPrecondition (),
                                                                                     aNSCtx,
                                                                                     aErrorList);
        if (aPrerequisite == null)
          continue;
        aBuilder.prerequisiteXPath (aPrerequisite.getXPath ());
      }

      final ICommonsMap <String, CustomErrorDetails> aCustomErrorDetails = new CommonsHashMap <> ();

      // Is something defined at the Schematron itself?
      if (aSCH.getOutput () != null)
      {
        final VesOutputType aOutput = aSCH.getOutput ();

        // Check for custom error levels
        if (aOutput.hasCustomErrorEntries ())
          for (final VesCustomErrorType aCustomError : aOutput.getCustomError ())
          {
            final String sKey = aCustomError.getId ();
            final EErrorLevel eErrorLevel = VESLoaderHelper.internalWrapErrorLevel (aCustomError.getLevel ());
            if (StringHelper.isNotEmpty (sKey))
              aCustomErrorDetails.put (sKey,
                                       new CustomErrorDetails (eErrorLevel,
                                                               aCustomError.getErrorTextPrefix (),
                                                               aCustomError.getErrorTextSuffix (),
                                                               aCustomError.getDescription ()));
          }
      }

      // Are we changing the output levels on a "required" resource?
      if (aLoadingRequiredVES != null && aLoadingRequiredVES.getOutput ().customErrorDetails ().isNotEmpty ())
      {
        // These ones overwrite the original ones
        aCustomErrorDetails.putAll (aLoadingRequiredVES.getOutput ().customErrorDetails ());
      }

      aBuilder.customErrorDetails (aCustomErrorDetails);

      // Optionally override the validation type specific "stop on error" default
      final Boolean aStopOnError = aSCH.isStopOnError ();
      if (aStopOnError != null)
        aBuilder.stopValidationOnError (aStopOnError.booleanValue ());

      final ValidationExecutorSchematron aExecutorSCH;
      try
      {
        aExecutorSCH = aBuilder.build ();
      }
      catch (final IllegalArgumentException | IllegalStateException ex)
      {
        // Should not happen, as all settings were checked before
        aErrorList.add (SingleError.builderError ()
                                   .errorText ("Failed to create the Schematron executor: " + ex.getMessage ())
                                   .linkedException (ex)
                                   .build ());
        continue;
      }

      // Optionally apply the Schematron only on parts of the document
      final VesXmlPartialType aPartial = aSCH.getPartial ();
      if (aPartial != null)
      {
        final ValidationExecutorPartial aExecutorPartial = _createPartialExecutor (aExecutorSCH,
                                                                                   aPartial,
                                                                                   aSCH.getPrecondition (),
                                                                                   aNSCtx,
                                                                                   aErrorList);
        if (aExecutorPartial == null)
          continue;

        LOGGER.info ("Loaded partial ValidationExecutorSchematron using resource type '" +
                     sResourceType +
                     "' and path '" +
                     aSCHKey.getPath () +
                     "' applied on '" +
                     aPartial.getXpath () +
                     "'");
        ret.add (aExecutorPartial);
      }
      else
      {
        LOGGER.info ("Loaded ValidationExecutorSchematron using resource type '" +
                     sResourceType +
                     "' and path '" +
                     aSCHKey.getPath () +
                     "'");
        ret.add (aExecutorSCH);
      }
    }

    return ret;
  }
}
