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

import java.util.Collection;
import java.util.Map;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.annotation.concurrent.ThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.annotation.style.ReturnsMutableObject;
import com.helger.base.concurrent.SimpleReadWriteLock;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.reflection.GenericReflection;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.CommonsTreeMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsMap;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.datetime.xml.XMLOffsetDate;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.phive.api.EValidationBaseType;
import com.helger.phive.api.execute.ValidationContext;
import com.helger.phive.api.execute.ValidationExecutionManager;
import com.helger.phive.api.executor.IValidationExecutor;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.executorset.ValidationExecutorSet;
import com.helger.phive.api.executorset.status.EValidationExecutorStatusType;
import com.helger.phive.api.executorset.status.IValidationExecutorSetStatus;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.source.IValidationSource;
import com.helger.phive.ves.model.v1.EVESSyntax;
import com.helger.phive.xml.partial.PartialContext;
import com.helger.phive.xml.partial.ValidationExecutorPartial;
import com.helger.phive.xml.prerequisite.XPathPrerequisite;
import com.helger.phive.xml.schematron.CustomErrorDetails;
import com.helger.phive.xml.schematron.ValidationExecutorSchematron;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.xml.namespace.MapBasedNamespaceContext;

/**
 * This class represents a single Loaded VES. It is filled by the {@link VESLoader} only, and can be
 * used for validation from multiple threads afterwards (lazy requirements are loaded only once).
 *
 * @author Philip Helger
 */
@ThreadSafe
public final class LoadedVES
{
  private static final Logger LOGGER = LoggerFactory.getLogger (LoadedVES.class);

  /**
   * Log the messages that were collected while lazily loading a required VES. Nobody else can see
   * them, because lazy loading happens during validation.
   *
   * @param aRequiredVESID
   *        The ID of the required VES that was loaded. May not be <code>null</code>.
   * @param aErrorList
   *        The collected messages. May not be <code>null</code>.
   */
  private static void _logDeferredLoadingMessages (@NonNull final DVRCoordinate aRequiredVESID,
                                                   @NonNull final ErrorList aErrorList)
  {
    for (final IError aError : aErrorList)
      LOGGER.warn ("Lazily loading required VES '" +
                   aRequiredVESID.getAsSingleID () +
                   "': " +
                   aError.getAsStringLocaleIndepdent ());
  }

  /**
   * A single license under which a VES is published.
   *
   * @param text
   *        The license text, name or URL as contained in the VES. May not be <code>null</code>.
   * @param spdxID
   *        The optional SPDX ID of the license. May be <code>null</code>.
   * @since 12.5.0
   */
  @Immutable
  public static record License (@NonNull String text, @Nullable String spdxID)
  {
    public License
    {
      ValueEnforcer.notNull (text, "Text");
    }
  }

  @Immutable
  public static final class Header
  {
    private final DVRCoordinate m_aVESID;
    private final String m_sName;
    private final XMLOffsetDate m_aReleased;
    private final EVESSyntax m_eVESSyntax;
    private final ICommonsList <License> m_aLicenses;
    private final ICommonsOrderedMap <String, String> m_aMetadata;

    Header (@NonNull final DVRCoordinate aVESID,
            @NonNull @Nonempty final String sName,
            @Nullable final XMLOffsetDate aReleased,
            @NonNull final EVESSyntax eVESSyntax,
            @NonNull final Collection <License> aLicenses,
            @NonNull final Map <String, String> aMetadata)
    {
      ValueEnforcer.notNull (aVESID, "VESID");
      ValueEnforcer.notEmpty (sName, "Name");
      ValueEnforcer.notNull (eVESSyntax, "VESSyntax");
      ValueEnforcer.notNullNoNullValue (aLicenses, "Licenses");
      ValueEnforcer.notNullNoNullValue (aMetadata, "Metadata");
      m_aVESID = aVESID;
      m_sName = sName;
      m_aReleased = aReleased;
      m_eVESSyntax = eVESSyntax;
      m_aLicenses = new CommonsArrayList <> (aLicenses);
      m_aMetadata = new CommonsLinkedHashMap <> (aMetadata);
    }

    @NonNull
    public DVRCoordinate getVESID ()
    {
      return m_aVESID;
    }

    @NonNull
    @Nonempty
    public String getName ()
    {
      return m_sName;
    }

    @Nullable
    public XMLOffsetDate getReleaseDate ()
    {
      return m_aReleased;
    }

    @NonNull
    public EVESSyntax getVESSyntax ()
    {
      return m_eVESSyntax;
    }

    /**
     * @return <code>true</code> if at least one license is present, <code>false</code> if not.
     * @since 12.5.0
     */
    public boolean hasLicense ()
    {
      return m_aLicenses.isNotEmpty ();
    }

    /**
     * @return All licenses under which the VES is published. If more than one license is present,
     *         the user has to choose one of them. Never <code>null</code> but maybe empty.
     * @since 12.5.0
     */
    @NonNull
    @ReturnsMutableCopy
    public ICommonsList <License> getAllLicenses ()
    {
      return m_aLicenses.getClone ();
    }

    /**
     * @return <code>true</code> if at least one metadata entry is present, <code>false</code> if
     *         not.
     * @since 12.5.0
     */
    public boolean hasMetadata ()
    {
      return m_aMetadata.isNotEmpty ();
    }

    /**
     * @return All metadata entries of the VES as key-value pairs, in the order of the VES. Never
     *         <code>null</code> but maybe empty.
     * @since 12.5.0
     */
    @NonNull
    @ReturnsMutableCopy
    public ICommonsOrderedMap <String, String> getAllMetadata ()
    {
      return m_aMetadata.getClone ();
    }
  }

  /**
   * Output processing specific settings
   *
   * @author Philip Helger
   */
  @NotThreadSafe
  public static final class OutputType
  {
    private final ICommonsMap <String, CustomErrorDetails> m_aCustomErrorDetails = new CommonsTreeMap <> ();

    public void addCustomErrorLevel (@NonNull final String sID, @NonNull final CustomErrorDetails aErrorDetail)
    {
      ValueEnforcer.notNull (sID, "ID");
      ValueEnforcer.notNull (aErrorDetail, "ErrorDetail");

      m_aCustomErrorDetails.put (sID, aErrorDetail);
    }

    @NonNull
    @ReturnsMutableCopy
    public ICommonsMap <String, CustomErrorDetails> getAllCustomErrorDetails ()
    {
      return m_aCustomErrorDetails.getClone ();
    }

    @NonNull
    @ReturnsMutableObject
    public ICommonsMap <String, CustomErrorDetails> customErrorDetails ()
    {
      return m_aCustomErrorDetails;
    }
  }

  /**
   * Required VES for this VES
   *
   * @author Philip Helger
   */
  @NotThreadSafe
  public static final class RequiredVES
  {
    private final DVRCoordinate m_aRequiredVESID;
    private final MapBasedNamespaceContext m_aNSCtx;
    private final OutputType m_aOutput;
    private final boolean m_bStopOnError;

    RequiredVES (@NonNull final DVRCoordinate aRequiredVESID,
                 @NonNull final MapBasedNamespaceContext aNSCtx,
                 @NonNull final OutputType aOutput,
                 final boolean bStopOnError)
    {
      ValueEnforcer.notNull (aRequiredVESID, "RequiredVESID");
      ValueEnforcer.notNull (aNSCtx, "NSCtx");
      ValueEnforcer.notNull (aOutput, "Output");
      m_aRequiredVESID = aRequiredVESID;
      m_aNSCtx = aNSCtx;
      m_aOutput = aOutput;
      m_bStopOnError = bStopOnError;
    }

    @NonNull
    public DVRCoordinate getRequiredVESID ()
    {
      return m_aRequiredVESID;
    }

    /**
     * @return The namespace context for the XPath expressions of a partial requirement. Never
     *         <code>null</code>. Always empty for a <code>requires</code> element, because only
     *         <code>partialRequires</code> elements contain namespaces.
     */
    @NonNull
    public MapBasedNamespaceContext getNamespaceContext ()
    {
      return m_aNSCtx;
    }

    @NonNull
    public OutputType getOutput ()
    {
      return m_aOutput;
    }

    public boolean isStopOnError ()
    {
      return m_bStopOnError;
    }
  }

  /**
   * VES that is applied on parts of the validated document only
   *
   * @author Philip Helger
   * @since 12.3.0
   */
  @NotThreadSafe
  public static final class PartialRequiredVES
  {
    private final RequiredVES m_aRequiredVES;
    private final PartialContext m_aPartialContext;
    private final XPathPrerequisite m_aPrerequisite;
    private final SimpleReadWriteLock m_aRWLock = new SimpleReadWriteLock ();
    private IVESSpecificDeferredLoader m_aLoader;
    private LoadedVES m_aLoaded;

    PartialRequiredVES (@NonNull final RequiredVES aRequiredVES,
                        @NonNull final PartialContext aPartialContext,
                        @Nullable final XPathPrerequisite aPrerequisite)
    {
      ValueEnforcer.notNull (aRequiredVES, "RequiredVES");
      ValueEnforcer.notNull (aPartialContext, "PartialContext");
      m_aRequiredVES = aRequiredVES;
      m_aPartialContext = aPartialContext;
      m_aPrerequisite = aPrerequisite;
    }

    /**
     * @return The details of the required VES. Never <code>null</code>.
     */
    @NonNull
    public RequiredVES getRequiredVES ()
    {
      return m_aRequiredVES;
    }

    /**
     * @return The partial context that selects the parts of the document. Never <code>null</code>.
     */
    @NonNull
    public PartialContext getPartialContext ()
    {
      return m_aPartialContext;
    }

    /**
     * @return The optional prerequisite that is evaluated on the complete document. May be
     *         <code>null</code>.
     * @since 13.0.0
     */
    @Nullable
    public XPathPrerequisite getPrerequisite ()
    {
      return m_aPrerequisite;
    }

    @NonNull
    private LoadedVES _getLoadedVESNotNull ()
    {
      LoadedVES ret = m_aRWLock.readLockedGet ( () -> m_aLoaded);
      if (ret == null)
      {
        ret = m_aRWLock.writeLockedGet ( () -> {
          // Check again, another thread may have loaded it in the meantime
          LoadedVES aLoaded = m_aLoaded;
          if (aLoaded == null)
          {
            final ErrorList aErrorList = new ErrorList ();
            m_aLoaded = aLoaded = m_aLoader.deferredLoad (aErrorList);
            if (aLoaded == null)
              throw new VESLoadingException ("Failed to load partially required VES '" +
                                             m_aRequiredVES.getRequiredVESID ().getAsSingleID () +
                                             "': " +
                                             aErrorList.getAllFailures ());
            _logDeferredLoadingMessages (m_aRequiredVES.getRequiredVESID (), aErrorList);
          }
          return aLoaded;
        });
      }
      if (ret.getHeader ().getVESSyntax () == EVESSyntax.EDIFACT || (ret.m_bFromExecutorSet && !ret._isXMLBased ()))
        throw new VESLoadingException ("The partially required VES '" +
                                       m_aRequiredVES.getRequiredVESID ().getAsSingleID () +
                                       "' must be XML based");
      return ret;
    }
  }

  private final Header m_aHeader;
  private final IValidationExecutorSetStatus m_aStatus;
  private final SimpleReadWriteLock m_aRWLock = new SimpleReadWriteLock ();
  private RequiredVES m_aRequires;
  private IVESSpecificDeferredLoader m_aRequiresLoader;
  private LoadedVES m_aLoadedRequires;
  private final ICommonsList <PartialRequiredVES> m_aPartialRequires = new CommonsArrayList <> ();
  private final ICommonsList <IValidationExecutor <? extends IValidationSource>> m_aExecutors = new CommonsArrayList <> ();

  private boolean m_bFromExecutorSet = false;
  // The executor set is created once on first use
  private IValidationExecutorSet <IValidationSource> m_aCachedVES;

  LoadedVES (@NonNull final Header aHeader, @NonNull final IValidationExecutorSetStatus aStatus)
  {
    ValueEnforcer.notNull (aHeader, "Header");
    ValueEnforcer.notNull (aStatus, "Status");
    m_aHeader = aHeader;
    m_aStatus = aStatus;
  }

  @NonNull
  private static EVESSyntax _getVESSyntax (@NonNull final IValidationExecutorSet <? extends IValidationSource> aVES)
  {
    boolean bSchematron = false;
    for (final IValidationExecutor <? extends IValidationSource> aExecutor : aVES)
    {
      final EValidationBaseType eBaseType = aExecutor.getValidationArtefact ().getValidationType ().getBaseType ();
      if (eBaseType.isEdifact ())
        return EVESSyntax.EDIFACT;
      if (eBaseType.isSchematron ())
        bSchematron = true;
    }
    return bSchematron ? EVESSyntax.SCHEMATRON : EVESSyntax.XSD;
  }

  /**
   * Create a loaded VES for a requirement that was resolved to an executor set by an
   * {@link IVESRequirementResolver}. The executors of the set are used as they are. Only if the
   * requirement contains custom error levels, the Schematron executors are cloned to apply them.
   *
   * @param aVES
   *        The executor set provided by the resolver. May not be <code>null</code>.
   * @param aRequiredVES
   *        The requirement that was resolved. May not be <code>null</code>.
   * @return The new loaded VES. Never <code>null</code>.
   */
  @NonNull
  static LoadedVES createForExecutorSet (@NonNull final IValidationExecutorSet <? extends IValidationSource> aVES,
                                         @NonNull final RequiredVES aRequiredVES)
  {
    ValueEnforcer.notNull (aVES, "VES");
    ValueEnforcer.notNull (aRequiredVES, "RequiredVES");

    final Header aHeader = new Header (aVES.getID (),
                                       aVES.getDisplayName (),
                                       null,
                                       _getVESSyntax (aVES),
                                       new CommonsArrayList <> (),
                                       new CommonsLinkedHashMap <> ());
    final LoadedVES ret = new LoadedVES (aHeader, aVES.getStatus ());
    ret.m_bFromExecutorSet = true;

    final ICommonsMap <String, CustomErrorDetails> aCustomErrorDetails = aRequiredVES.getOutput ()
                                                                                     .customErrorDetails ();
    for (final IValidationExecutor <? extends IValidationSource> aExecutor : aVES)
    {
      if (aCustomErrorDetails.isNotEmpty () && aExecutor instanceof final ValidationExecutorSchematron aExecutorSCH)
      {
        // Executors are immutable - a variant is created
        ret.addExecutor (aExecutorSCH.getWithCustomErrorDetails (aCustomErrorDetails));
      }
      else
        ret.addExecutor (aExecutor);
    }
    return ret;
  }

  /**
   * @return The header of the loaded VES. Never <code>null</code>.
   */
  @NonNull
  public Header getHeader ()
  {
    return m_aHeader;
  }

  /**
   * @return The status information of the loaded VES. Never <code>null</code>.
   */
  @NonNull
  public IValidationExecutorSetStatus getStatus ()
  {
    return m_aStatus;
  }

  void setLazyRequires (@NonNull final RequiredVES aRequirement,
                        @NonNull final IVESSpecificDeferredLoader aDeferredLoader)
  {
    m_aCachedVES = null;
    ValueEnforcer.notNull (aRequirement, "Requirement");
    ValueEnforcer.notNull (aDeferredLoader, "DeferredLoader");
    if (m_aRequires != null)
      throw new IllegalStateException ("You can only set on Requires element");
    m_aRequires = aRequirement;
    m_aLoadedRequires = null;
    m_aRequiresLoader = aDeferredLoader;
  }

  void setEagerRequires (@NonNull final RequiredVES aRequirement, @NonNull final LoadedVES aLoadedVES)
  {
    m_aCachedVES = null;
    ValueEnforcer.notNull (aRequirement, "Requirement");
    ValueEnforcer.notNull (aLoadedVES, "LoadedVES");
    if (m_aRequires != null)
      throw new IllegalStateException ("You can only set on Requires element");
    m_aRequires = aRequirement;
    m_aLoadedRequires = aLoadedVES;
    m_aRequiresLoader = null;
  }

  void addLazyPartialRequires (@NonNull final PartialRequiredVES aRequirement,
                               @NonNull final IVESSpecificDeferredLoader aDeferredLoader)
  {
    m_aCachedVES = null;
    ValueEnforcer.notNull (aRequirement, "Requirement");
    ValueEnforcer.notNull (aDeferredLoader, "DeferredLoader");
    aRequirement.m_aLoaded = null;
    aRequirement.m_aLoader = aDeferredLoader;
    m_aPartialRequires.add (aRequirement);
  }

  void addEagerPartialRequires (@NonNull final PartialRequiredVES aRequirement, @NonNull final LoadedVES aLoadedVES)
  {
    m_aCachedVES = null;
    ValueEnforcer.notNull (aRequirement, "Requirement");
    ValueEnforcer.notNull (aLoadedVES, "LoadedVES");
    aRequirement.m_aLoaded = aLoadedVES;
    aRequirement.m_aLoader = null;
    m_aPartialRequires.add (aRequirement);
  }

  /**
   * @return A copy of all VES that are applied on parts of the validated document only. Never
   *         <code>null</code> but maybe empty.
   * @since 12.3.0
   */
  @NonNull
  @ReturnsMutableCopy
  public ICommonsList <PartialRequiredVES> getAllPartialRequires ()
  {
    return m_aPartialRequires.getClone ();
  }

  /**
   * @return <code>true</code> if this VES was not loaded from the repository but was resolved to an
   *         executor set by an {@link IVESRequirementResolver}.
   * @since 12.4.0
   */
  public boolean isFromExecutorSet ()
  {
    return m_bFromExecutorSet;
  }

  /**
   * @return <code>true</code> if a validation executor is present, <code>false</code> if not.
   */
  public boolean hasExecutor ()
  {
    return m_aExecutors.isNotEmpty ();
  }

  void addExecutor (@Nullable final IValidationExecutor <? extends IValidationSource> aExecutor)
  {
    m_aCachedVES = null;
    if (aExecutor != null)
      m_aExecutors.add (aExecutor);
  }

  void addExecutors (@Nullable final Collection <? extends IValidationExecutor <? extends IValidationSource>> aExecutors)
  {
    if (aExecutors != null)
      for (final IValidationExecutor <? extends IValidationSource> aExecutor : aExecutors)
        addExecutor (aExecutor);
  }

  @NonNull
  private LoadedVES _getLoadedVESRequiresNotNull ()
  {
    final LoadedVES ret = m_aRWLock.readLockedGet ( () -> m_aLoadedRequires);
    if (ret != null)
      return ret;

    return m_aRWLock.writeLockedGet ( () -> {
      // Check again, another thread may have loaded it in the meantime
      LoadedVES aLoaded = m_aLoadedRequires;
      if (aLoaded == null)
      {
        final ErrorList aErrorList = new ErrorList ();
        m_aLoadedRequires = aLoaded = m_aRequiresLoader.deferredLoad (aErrorList);
        if (aLoaded == null)
          throw new VESLoadingException ("Failed to load required VES '" +
                                         m_aRequires.getRequiredVESID ().getAsSingleID () +
                                         "': " +
                                         aErrorList.getAllFailures ());
        // The messages of a successful load (e.g. warnings) would be lost otherwise
        _logDeferredLoadingMessages (m_aRequires.getRequiredVESID (), aErrorList);
      }
      return aLoaded;
    });
  }

  /**
   * @return <code>true</code> if all own executors are XML based. Requirements are not considered.
   */
  private boolean _isXMLBased ()
  {
    for (final IValidationExecutor <?> aExecutor : m_aExecutors)
    {
      final EValidationBaseType eBaseType = aExecutor.getValidationArtefact ().getValidationType ().getBaseType ();
      if (!eBaseType.isXML () && !eBaseType.isXSD () && !eBaseType.isSchematron ())
        return false;
    }
    return true;
  }

  /**
   * Make sure that the validation stops after the passed executor, if it creates an error.
   *
   * @param aExecutor
   *        The executor to use. May not be <code>null</code>.
   * @return The passed executor, if it already stops on error, or a variant of it that stops on
   *         error
   */
  @NonNull
  private static IValidationExecutor <IValidationSource> _getStoppingOnError (@NonNull final IValidationExecutor <IValidationSource> aExecutor)
  {
    return aExecutor.getWithStopValidationOnError (true);
  }

  @NonNull
  @ReturnsMutableObject
  private ICommonsList <IValidationExecutor <IValidationSource>> _getValidationExecutorsRecursive ()
  {
    final ICommonsList <IValidationExecutor <IValidationSource>> ret;
    if (m_aRequires == null)
    {
      // We don't have a required, so we're the root
      ret = new CommonsArrayList <> ();
    }
    else
    {
      // Take the one from required
      ret = _getLoadedVESRequiresNotNull ()._getValidationExecutorsRecursive ();

      // All subsequent executors are skipped, if one of the required ones creates an error
      if (m_aRequires.isStopOnError ())
        ret.replaceAll (LoadedVES::_getStoppingOnError);
    }

    // Add the executors of the partially required VES, applied on the parts only
    for (final PartialRequiredVES aPartialRequires : m_aPartialRequires)
      for (final IValidationExecutor <IValidationSource> aExecutor : aPartialRequires._getLoadedVESNotNull ()
                                                                                     ._getValidationExecutorsRecursive ())
      {
        final IValidationExecutor <IValidationSourceXML> aExecutorXML = GenericReflection.uncheckedCast (aExecutor);
        ValidationExecutorPartial aExecutorPartial = new ValidationExecutorPartial (aExecutorXML,
                                                                                    aPartialRequires.getPartialContext (),
                                                                                    aPartialRequires.getPrerequisite ());
        // All subsequent executors are skipped, if one of the partially required ones creates an
        // error
        if (aPartialRequires.getRequiredVES ().isStopOnError ())
          aExecutorPartial = aExecutorPartial.getWithStopValidationOnError (true);
        ret.add (GenericReflection.uncheckedCast (aExecutorPartial));
      }

    // Add our executors
    for (final IValidationExecutor <?> aExecutor : m_aExecutors)
      ret.add (GenericReflection.uncheckedCast (aExecutor));
    return ret;
  }

  @NonNull
  public EValidationExecutorStatusType getExecutorStatusType ()
  {
    // Local status first, because in case of failure, this is a quicker break
    final EValidationExecutorStatusType ret = m_aStatus.getType ();
    if (!ret.isValid ())
      return ret;

    // Requirement present
    if (m_aRequires != null)
    {
      final EValidationExecutorStatusType eRequires = _getLoadedVESRequiresNotNull ().getExecutorStatusType ();
      if (!eRequires.isValid ())
        return eRequires;
    }

    // Partial requirements present
    for (final PartialRequiredVES aPartialRequires : m_aPartialRequires)
    {
      final EValidationExecutorStatusType ePartialRequires = aPartialRequires._getLoadedVESNotNull ()
                                                                             .getExecutorStatusType ();
      if (!ePartialRequires.isValid ())
        return ePartialRequires;
    }

    return EValidationExecutorStatusType.VALID;
  }

  /**
   * @return The {@link IValidationExecutorSet} that can be used to perform validation. It is
   *         created on the first call (loading lazy requirements) and reused afterwards. Never
   *         <code>null</code>.
   * @since 12.1.0
   */
  @NonNull
  public IValidationExecutorSet <IValidationSource> createVES ()
  {
    final IValidationExecutorSet <IValidationSource> ret = m_aRWLock.readLockedGet ( () -> m_aCachedVES);
    if (ret != null)
      return ret;

    return m_aRWLock.writeLockedGet ( () -> {
      // Check again, another thread may have created it in the meantime
      IValidationExecutorSet <IValidationSource> aVES = m_aCachedVES;
      if (aVES == null)
      {
        if (!hasExecutor ())
          throw new VESLoadingException ("The loaded VES has no Executor and can therefore not be used for validating objects");

        // Build executors
        final ICommonsList <IValidationExecutor <IValidationSource>> aExecutors = _getValidationExecutorsRecursive ();

        // Assemble VES - the executors are immutable, so it can be reused
        m_aCachedVES = aVES = ValidationExecutorSet.create (m_aHeader.getVESID (),
                                                            m_aHeader.getName (),
                                                            m_aStatus,
                                                            aExecutors);
      }
      return aVES;
    });
  }

  /**
   * Validate the provided source with this VES.
   *
   * @param aValidationSource
   *        The source to validate. May not be <code>null</code>.
   * @param aValidationResultList
   *        The result list to be filled. May not be <code>null</code>.
   * @param aContext
   *        The context of the validation run. May not be <code>null</code>. Since 13.0.0
   */
  public void applyValidation (@NonNull final IValidationSource aValidationSource,
                               @NonNull final ValidationResultList aValidationResultList,
                               @NonNull final ValidationContext aContext)
  {
    ValueEnforcer.notNull (aValidationSource, "ValidationSource");
    ValueEnforcer.notNull (aValidationResultList, "ValidationResultList");
    ValueEnforcer.notNull (aContext, "Context");

    // Assemble VES
    final IValidationExecutorSet <IValidationSource> aVES = createVES ();

    // Validate
    ValidationExecutionManager.executeValidation (aVES, aValidationSource, aValidationResultList, aContext);
  }
}
