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

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Set;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.GuardedBy;
import com.helger.annotation.concurrent.ThreadSafe;
import com.helger.annotation.style.ReturnsMutableCopy;
import com.helger.base.clone.ICloneable;
import com.helger.base.concurrent.SimpleReadWriteLock;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.state.ESuccess;
import com.helger.base.string.StringHelper;
import com.helger.base.string.StringImplode;
import com.helger.base.timing.StopWatch;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.datetime.helper.PDTFactory;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.IRepoStorageReadItem;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.RepoStorageReadableResource;
import com.helger.diver.repo.toc.IRepoStorageWithToc;
import com.helger.io.resource.IReadableResource;
import com.helger.phive.api.execute.ValidationContext;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.executorset.status.IValidationExecutorSetStatus;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatus;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.source.IValidationSource;
import com.helger.phive.ves.model.v1.EVESSyntax;
import com.helger.phive.ves.model.v1.VES1Marshaller;
import com.helger.phive.ves.model.v1.VESStatus1Helper;
import com.helger.phive.ves.model.v1.VESStatus1Marshaller;
import com.helger.phive.ves.v10.VesCustomErrorType;
import com.helger.phive.ves.v10.VesOutputType;
import com.helger.phive.ves.v10.VesPartialRequiresType;
import com.helger.phive.ves.v10.VesRequiresType;
import com.helger.phive.ves.v10.VesStatusType;
import com.helger.phive.ves.v10.VesType;
import com.helger.phive.xml.partial.PartialContext;
import com.helger.phive.xml.prerequisite.XPathPrerequisite;
import com.helger.phive.xml.schematron.CustomErrorDetails;
import com.helger.xml.namespace.MapBasedNamespaceContext;

/**
 * This class loads VES data into {@link LoadedVES} objects. It supports dynamic rule creation for
 * each syntax, using the {@link IVESLoaderXSD}, {@link IVESLoaderSchematron} and
 * {@link IVESLoaderEdifact} classes. By default only XSD and Schematron are support. Edifact needs
 * to be implemented manually.
 *
 * @author Philip Helger
 */
@ThreadSafe
public final class VESLoader
{
  /**
   * File extension for VES files
   */
  public static final String FILE_EXT_VES = ".ves";
  /**
   * File extension for status files
   */
  public static final String FILE_EXT_STATUS = ".status";

  /** The only supported precondition type */
  public static final String PRECONDITION_TYPE_XPATH = "xpath";

  private static final Logger LOGGER = LoggerFactory.getLogger (VESLoader.class);
  private static final Duration DURATION_WARN = Duration.ofMillis (500);

  private final IRepoStorageWithToc m_aRepo;
  private final VESLoaderConfig m_aConfig;

  /**
   * Constructor with the default configuration.
   *
   * @param aRepo
   *        The repository to load from. May not be <code>null</code>.
   */
  public VESLoader (@NonNull final IRepoStorageWithToc aRepo)
  {
    this (aRepo, VESLoaderConfig.createDefault ());
  }

  /**
   * Constructor
   *
   * @param aRepo
   *        The repository to load from. May not be <code>null</code>.
   * @param aConfig
   *        The configuration to use. May not be <code>null</code>.
   * @since 13.0.0
   */
  public VESLoader (@NonNull final IRepoStorageWithToc aRepo, @NonNull final VESLoaderConfig aConfig)
  {
    ValueEnforcer.notNull (aRepo, "Repo");
    ValueEnforcer.notNull (aConfig, "Config");
    m_aRepo = aRepo;
    m_aConfig = aConfig;
  }

  /**
   * @return The configuration of this loader. Never <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  public VESLoaderConfig getConfig ()
  {
    return m_aConfig;
  }

  /**
   * The internal loader status. It contains the chain of VESIDs that are currently being loaded, to
   * detect circular dependencies. A VESID is added when its loading starts and removed when its
   * loading finished, so that the same VES may be required multiple times (e.g. by sibling
   * requirements), as long as it is not part of its own requirement chain.
   */
  @ThreadSafe
  public static final class VESLoaderStatus implements ICloneable <VESLoaderStatus>
  {
    private final SimpleReadWriteLock m_aRWLock = new SimpleReadWriteLock ();
    @GuardedBy ("m_aRWLock")
    private final ICommonsList <DVRCoordinate> m_aChain = new CommonsArrayList <> ();

    public VESLoaderStatus ()
    {}

    private VESLoaderStatus (@NonNull final VESLoaderStatus aOther)
    {
      m_aChain.addAll (aOther.m_aRWLock.readLockedGet (aOther.m_aChain::getClone));
    }

    /**
     * @return <code>true</code> if no VES is currently being loaded.
     * @since 13.0.0
     */
    public boolean isEmpty ()
    {
      return m_aRWLock.readLockedBoolean (m_aChain::isEmpty);
    }

    /**
     * Mark the start of loading the provided VESID.
     *
     * @param aVESID
     *        The VESID to be loaded. May not be <code>null</code>.
     * @return {@link ESuccess#FAILURE} if the VESID is already part of the current loading chain,
     *         which means there is a circular dependency.
     * @since 13.0.0
     */
    @NonNull
    public ESuccess pushVESID (@NonNull final DVRCoordinate aVESID)
    {
      ValueEnforcer.notNull (aVESID, "VESID");
      return m_aRWLock.writeLockedGet (() -> {
        if (m_aChain.contains (aVESID))
          return ESuccess.FAILURE;
        m_aChain.add (aVESID);
        return ESuccess.SUCCESS;
      });
    }

    /**
     * Mark the end of loading the provided VESID. Must be called exactly once for every successful
     * call to {@link #pushVESID(DVRCoordinate)}.
     *
     * @param aVESID
     *        The VESID that was loaded. May not be <code>null</code>.
     * @since 13.0.0
     */
    public void popVESID (@NonNull final DVRCoordinate aVESID)
    {
      ValueEnforcer.notNull (aVESID, "VESID");
      m_aRWLock.writeLocked (() -> {
        if (m_aChain.isEmpty () || !m_aChain.getLastOrNull ().equals (aVESID))
          throw new IllegalStateException ("The VESID '" +
                                           aVESID.getAsSingleID () +
                                           "' is not the last one in the loading chain " +
                                           m_aChain);
        m_aChain.removeLastOrNull ();
      });
    }

    @NonNull
    @Nonempty
    public String getDependencyChain (@Nullable final DVRCoordinate aLastOne)
    {
      final ICommonsList <DVRCoordinate> aList = m_aRWLock.readLockedGet (m_aChain::getClone);
      if (aLastOne != null)
        aList.add (aLastOne);
      return StringImplode.imploder ().source (aList, x -> "'" + x.getAsSingleID () + "'").separator (" -> ").build ();
    }

    /**
     * @return A copy of this status, with the current loading chain. Used for deferred loading of
     *         requirements, which happens after the loading of the requiring VES finished.
     * @since 13.0.0
     */
    @NonNull
    @ReturnsMutableCopy
    public VESLoaderStatus getClone ()
    {
      return new VESLoaderStatus (this);
    }
  }

  private static LoadedVES.@NonNull OutputType _wrap (@Nullable final VesOutputType aOutput)
  {
    final LoadedVES.OutputType ret = new LoadedVES.OutputType ();
    if (aOutput != null)
      for (final VesCustomErrorType aCustomError : aOutput.getCustomError ())
      {
        ret.addCustomErrorLevel (aCustomError.getId (),
                                 new CustomErrorDetails (VESLoaderHelper.internalWrapErrorLevel (aCustomError.getLevel ()),
                                                         aCustomError.getErrorTextPrefix (),
                                                         aCustomError.getErrorTextSuffix (),
                                                         aCustomError.getDescription ()));
      }
    return ret;
  }

  @Nullable
  public LoadedVES convertToLoadedVES (@NonNull final IValidationExecutorSetStatus aStatus,
                                       @NonNull final VesType aSrcVes,
                                       @NonNull final VESLoaderStatus aLoaderStatus,
                                       @NonNull final ErrorList aLoadingErrors)
  {
    return _convertToLoadedVES (aStatus, null, aSrcVes, aLoaderStatus, aLoadingErrors);
  }

  @Nullable
  private LoadedVES _convertToLoadedVES (@NonNull final IValidationExecutorSetStatus aStatus,
                                         final LoadedVES.@Nullable RequiredVES aLoadingRequiredVES,
                                         @NonNull final VesType aSrcVes,
                                         @NonNull final VESLoaderStatus aLoaderStatus,
                                         @NonNull final ErrorList aLoadingErrors)
  {
    ValueEnforcer.notNull (aStatus, "Status");
    ValueEnforcer.notNull (aSrcVes, "VES");
    ValueEnforcer.notNull (aLoaderStatus, "LoaderStatus");
    ValueEnforcer.notNull (aLoadingErrors, "LoadingErrors");

    final EVESSyntax eSyntax = aSrcVes.getXsd () != null ? EVESSyntax.XSD
                                                         : !aSrcVes.getSchematron ().isEmpty () ? EVESSyntax.SCHEMATRON
                                                                                                : EVESSyntax.EDIFACT;

    final ICommonsOrderedMap <String, String> aMetadata = VESMetadataHelper.readMetadata (aSrcVes, aLoadingErrors);
    if (aMetadata == null)
      return null;

    // Extract data
    final DVRCoordinate aVESID = VESLoaderHelper.internalCreateVESID (aSrcVes.getGroupId (),
                                                                      aSrcVes.getArtifactId (),
                                                                      aSrcVes.getVersion (),
                                                                      aSrcVes.getClassifier (),
                                                                      "VES",
                                                                      aLoadingErrors);
    if (aVESID == null)
      return null;
    final LoadedVES.Header aHeader = new LoadedVES.Header (aVESID,
                                                           aSrcVes.getName (),
                                                           aSrcVes.getReleased (),
                                                           eSyntax,
                                                           new CommonsArrayList <> (aSrcVes.getLicense (),
                                                                                    x -> new LoadedVES.License (StringHelper.getNotNull (StringHelper.trim (x.getValue ())),
                                                                                                                x.getSpdxid ())),
                                                           aMetadata);
    final LoadedVES ret = new LoadedVES (aHeader, aStatus);
    if (aSrcVes.getRequires () != null)
    {
      final VesRequiresType aSrcReq = aSrcVes.getRequires ();
      final DVRCoordinate aRequiredVESID = VESLoaderHelper.internalCreateVESID (aSrcReq.getGroupId (),
                                                                                aSrcReq.getArtifactId (),
                                                                                aSrcReq.getVersion (),
                                                                                aSrcReq.getClassifier (),
                                                                                "required VES",
                                                                                aLoadingErrors);
      if (aRequiredVESID == null)
        return null;
      final LoadedVES.RequiredVES aSrcRequiredVES = new LoadedVES.RequiredVES (aRequiredVESID,
                                                                               // Namespaces are
                                                                               // only needed for
                                                                               // partial
                                                                               // requirements
                                                                               new MapBasedNamespaceContext (),
                                                                               _wrap (aSrcReq.getOutput ()),
                                                                               aSrcReq.isStopOnError ());
      if (m_aConfig.isUseEagerRequirementLoading ())
      {
        // Eager loading

        // Recursive load required artefact; required to have this in scope
        final LoadedVES aLoadedRequirement = _loadRequiredVES (aSrcRequiredVES, aLoaderStatus, aLoadingErrors);
        if (aLoadedRequirement == null)
        {
          aLoadingErrors.add (SingleError.builderError ()
                                         .errorText ("Failed to load required VESID '" +
                                                     aSrcRequiredVES.getRequiredVESID ().getAsSingleID () +
                                                     "' [eager]")
                                         .build ());
          return null;
        }

        ret.setEagerRequires (aSrcRequiredVES, aLoadedRequirement);
      }
      else
      {
        // Lazy loading
        // The loading chain at this point - each deferred load works on its own copy
        final VESLoaderStatus aLoaderStatusSnapshot = aLoaderStatus.getClone ();
        ret.setLazyRequires (aSrcRequiredVES, aLocalErrorList -> {
          // Use this deferred loader, to ensure the same surrounding VESLoader
          // instance is used
          // Recursive load required artefact; required to have this in scope
          final LoadedVES aLoadedRequirement = _loadRequiredVES (aSrcRequiredVES,
                                                                 aLoaderStatusSnapshot.getClone (),
                                                                 aLocalErrorList);
          if (aLoadedRequirement == null)
          {
            throw new VESLoadingException ("Failed to load required VESID '" +
                                           aSrcRequiredVES.getRequiredVESID ().getAsSingleID () +
                                           "' [lazy]: " +
                                           StringImplode.imploder ()
                                                        .source (aLocalErrorList, IError::getAsStringLocaleIndepdent)
                                                        .separator ("\n  ")
                                                        .build ());
          }
          return aLoadedRequirement;
        });
      }
    }

    // Optional VES that are applied on parts of the document only
    for (final VesPartialRequiresType aSrcPartialReq : aSrcVes.getPartialRequires ())
    {
      final DVRCoordinate aRequiredVESID = VESLoaderHelper.internalCreateVESID (aSrcPartialReq.getGroupId (),
                                                                                aSrcPartialReq.getArtifactId (),
                                                                                aSrcPartialReq.getVersion (),
                                                                                aSrcPartialReq.getClassifier (),
                                                                                "partially required VES",
                                                                                aLoadingErrors);
      if (aRequiredVESID == null)
        return null;
      final MapBasedNamespaceContext aPartialNSCtx = new MapBasedNamespaceContext ();
      if (!VESLoaderHelper.internalWrapNamespaceList (aSrcPartialReq.getNamespaces (), aPartialNSCtx, aLoadingErrors))
        return null;
      final LoadedVES.RequiredVES aSrcRequiredVES = new LoadedVES.RequiredVES (aRequiredVESID,
                                                                               aPartialNSCtx,
                                                                               _wrap (aSrcPartialReq.getOutput ()),
                                                                               aSrcPartialReq.isStopOnError ());

      // The namespaces of the partial requirement are used for all XPath expressions
      final MapBasedNamespaceContext aNSCtx = aSrcRequiredVES.getNamespaceContext ();
      final PartialContext aPartialContext = VESLoaderHelper.internalCreatePartialContext (aSrcPartialReq.getPartial (),
                                                                                           aNSCtx,
                                                                                           aLoadingErrors);
      if (aPartialContext == null)
        return null;

      XPathPrerequisite aPrerequisite = null;
      if (aSrcPartialReq.getPrecondition () != null)
      {
        aPrerequisite = VESLoaderHelper.internalCreatePrerequisite (aSrcPartialReq.getPrecondition (),
                                                                    aNSCtx,
                                                                    aLoadingErrors);
        if (aPrerequisite == null)
          return null;
      }

      final LoadedVES.PartialRequiredVES aPartialRequiredVES = new LoadedVES.PartialRequiredVES (aSrcRequiredVES,
                                                                                                 aPartialContext,
                                                                                                 aPrerequisite);
      if (m_aConfig.isUseEagerRequirementLoading ())
      {
        // Eager loading
        final LoadedVES aLoadedRequirement = _loadRequiredVES (aSrcRequiredVES, aLoaderStatus, aLoadingErrors);
        if (aLoadedRequirement == null)
        {
          aLoadingErrors.add (SingleError.builderError ()
                                         .errorText ("Failed to load partially required VESID '" +
                                                     aSrcRequiredVES.getRequiredVESID ().getAsSingleID () +
                                                     "' [eager]")
                                         .build ());
          return null;
        }

        ret.addEagerPartialRequires (aPartialRequiredVES, aLoadedRequirement);
      }
      else
      {
        // Lazy loading
        // The loading chain at this point - each deferred load works on its own copy
        final VESLoaderStatus aLoaderStatusSnapshot = aLoaderStatus.getClone ();
        ret.addLazyPartialRequires (aPartialRequiredVES, aLocalErrorList -> {
          final LoadedVES aLoadedRequirement = _loadRequiredVES (aSrcRequiredVES,
                                                                 aLoaderStatusSnapshot.getClone (),
                                                                 aLocalErrorList);
          if (aLoadedRequirement == null)
          {
            throw new VESLoadingException ("Failed to load partially required VESID '" +
                                           aSrcRequiredVES.getRequiredVESID ().getAsSingleID () +
                                           "' [lazy]: " +
                                           StringImplode.imploder ()
                                                        .source (aLocalErrorList, IError::getAsStringLocaleIndepdent)
                                                        .separator ("\n  ")
                                                        .build ());
          }
          return aLoadedRequirement;
        });
      }
    }

    final IVESResourceLoader aResourceLoader = (aResourceVESID, sFileExt) -> {
      // Always eager loading

      final RepoStorageKeyOfArtefact aRepoKey = RepoStorageKeyOfArtefact.of (aResourceVESID, sFileExt);
      return m_aRepo.read (aRepoKey);
    };

    // Errors of the executor loaders are collected separately, so that a VES with a failed
    // validation layer is not returned with the remaining layers only
    final ErrorList aExecutorErrors = new ErrorList ();
    if (aSrcVes.getXsd () != null)
    {
      // XSD
      final IVESLoaderXSD aLoader = m_aConfig.getLoaderXSD ();
      if (aLoader != null)
      {
        ret.addExecutor (aLoader.loadXSD (m_aRepo,
                                          aSrcVes.getXsd (),
                                          aLoadingRequiredVES,
                                          aExecutorErrors,
                                          aResourceLoader));
      }
      else
      {
        aExecutorErrors.add (SingleError.builderError ()
                                        .errorText ("The VES contains an XSD element, but no XSD loader is present")
                                        .build ());
      }
    }
    else
      if (!aSrcVes.getSchematron ().isEmpty ())
      {
        // Schematron
        final IVESLoaderSchematron aLoader = m_aConfig.getLoaderSchematron ();
        if (aLoader != null)
        {
          ret.addExecutors (aLoader.loadSchematrons (m_aRepo,
                                                     aSrcVes.getSchematron (),
                                                     aLoadingRequiredVES,
                                                     aExecutorErrors,
                                                     aResourceLoader));
        }
        else
        {
          aExecutorErrors.add (SingleError.builderError ()
                                          .errorText ("The VES contains a Schematron element, but no Schematron loader is present")
                                          .build ());
        }
      }
      else
        if (aSrcVes.getEdifact () != null)
        {
          // EDIFACT
          final IVESLoaderEdifact aLoader = m_aConfig.getLoaderEdifact ();
          if (aLoader != null)
          {
            ret.addExecutor (aLoader.loadEdifact (m_aRepo,
                                                  aSrcVes.getEdifact (),
                                                  aLoadingRequiredVES,
                                                  aExecutorErrors,
                                                  aResourceLoader));
          }
          else
          {
            aExecutorErrors.add (SingleError.builderError ()
                                            .errorText ("The VES contains an Edifact element, but no Edifact loader is present")
                                            .build ());
          }
        }
        else
          throw new IllegalStateException ("Unsupported base syntax");

    aLoadingErrors.addAll (aExecutorErrors);
    if (aExecutorErrors.containsAtLeastOneError ())
      return null;

    if (!ret.hasExecutor ())
    {
      aLoadingErrors.add (SingleError.builderError ()
                                     .errorText ("The loaded VES contains no Validation Executor and is therefore not usable")
                                     .build ());
      return null;
    }

    return ret;
  }

  @Nullable
  public LoadedVES loadVESDirect (@NonNull final IReadableResource aVESRes, @NonNull final ErrorList aLoadingErrors)
  {
    return loadVESDirect (ValidationExecutorSetStatus.createValidNow (),
                          aVESRes,
                          new VESLoaderStatus (),
                          aLoadingErrors);
  }

  @Nullable
  public LoadedVES loadVESDirect (@NonNull final IValidationExecutorSetStatus aStatus,
                                  @NonNull final IReadableResource aVESRes,
                                  @NonNull final VESLoaderStatus aLoaderStatus,
                                  @NonNull final ErrorList aLoadingErrors)
  {
    ValueEnforcer.notNull (aStatus, "Status");
    ValueEnforcer.notNull (aVESRes, "VESRes");
    ValueEnforcer.notNull (aLoaderStatus, "LoaderStatus");
    ValueEnforcer.notNull (aLoadingErrors, "LoadingErrors");

    // Read VES as XML
    final VesType aVES = new VES1Marshaller ().setCollectErrors (aLoadingErrors).read (aVESRes);
    if (aVES == null)
    {
      // Error in XML
      aLoadingErrors.add (SingleError.builderError ()
                                     .errorFieldName (aVESRes.getPath ())
                                     .errorText ("Failed to read VES as XML.")
                                     .build ());
      return null;
    }

    // Build VESID
    final DVRCoordinate aVESID = VESLoaderHelper.internalCreateVESID (aVES.getGroupId (),
                                                                      aVES.getArtifactId (),
                                                                      aVES.getVersion (),
                                                                      aVES.getClassifier (),
                                                                      "VES",
                                                                      aLoadingErrors);
    if (aVESID == null)
      return null;

    LOGGER.info ("Trying to read VESID '" + aVESID.getAsSingleID () + "' directly");

    // Ensure the VESID is not yet in the loader chain
    if (aLoaderStatus.pushVESID (aVESID).isFailure ())
    {
      aLoadingErrors.add (SingleError.builderError ()
                                     .errorText ("The VESID '" +
                                                 aVESID.getAsSingleID () +
                                                 "' is already being loaded. It seems like you have a circular dependency: " +
                                                 aLoaderStatus.getDependencyChain (aVESID))
                                     .build ());
      return null;
    }

    try
    {
      // Convert to loaded VES
      return convertToLoadedVES (aStatus, aVES, aLoaderStatus, aLoadingErrors);
    }
    finally
    {
      aLoaderStatus.popVESID (aVESID);
    }
  }

  /**
   * Resolve the provided VESID with a pseudo version to a static version.
   *
   * @param aVESID
   *        The VESID with the pseudo version. May not be <code>null</code>.
   * @param aVersionsToIgnore
   *        An optional set of static versions that should be ignored and not returned. May be
   *        <code>null</code>.
   * @param aCheckDateTime
   *        The date and time for which the resolution should be performed. If <code>null</code> the
   *        current date and time will be used.
   * @return <code>null</code> if the pseudo version could not be resolved.
   * @since 9.2.1
   */
  @Nullable
  public DVRCoordinate resolvePseudoVersion (@NonNull final DVRCoordinate aVESID,
                                             @Nullable final Set <String> aVersionsToIgnore,
                                             @Nullable final OffsetDateTime aCheckDateTime)
  {
    return VESLoaderPseudoVersionResolver.resolvePseudoVersion (m_aRepo, aVESID, aVersionsToIgnore, aCheckDateTime);
  }

  /**
   * Load a VES by the provided VESID and fill all errors into the provided {@link ErrorList}.
   *
   * @param aVESID
   *        The VESID to load. May not be <code>null</code>.
   * @param aLoadingErrors
   *        The loading error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if loading failed
   */
  @Nullable
  public LoadedVES loadVESFromRepo (@NonNull final DVRCoordinate aVESID, @NonNull final ErrorList aLoadingErrors)
  {
    return _loadVESFromRepo (aVESID, null, new VESLoaderStatus (), aLoadingErrors);
  }

  /**
   * Load a VES by the provided VESID and fill all errors into the provided {@link ErrorList}.
   *
   * @param aVESID
   *        The VESID to load. May not be <code>null</code>.
   * @param aLoaderStatus
   *        The internal loader status to be used, to make sure no cycles etc. are contained
   * @param aLoadingErrors
   *        The loading error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if loading failed
   */
  @Nullable
  public LoadedVES loadVESFromRepo (@NonNull final DVRCoordinate aVESID,
                                    @NonNull final VESLoaderStatus aLoaderStatus,
                                    @NonNull final ErrorList aLoadingErrors)
  {
    return _loadVESFromRepo (aVESID, null, aLoaderStatus, aLoadingErrors);
  }

  /**
   * Load a VES by the provided VESID and fill all errors into the provided {@link ErrorList}.
   *
   * @param aVESID
   *        The VESID to load. May be a static version or a pseudo version. May not be
   *        <code>null</code>.
   * @param aLoadingRequiredVES
   *        The required VES that is currently loaded. May be <code>null</code>.
   * @param aLoaderStatus
   *        The internal loader status to be used, to make sure no cycles etc. are contained
   * @param aLoadingErrors
   *        The loading error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if loading failed
   */
  @Nullable
  private LoadedVES _loadVESFromRepo (@NonNull final DVRCoordinate aVESID,
                                      final LoadedVES.@Nullable RequiredVES aLoadingRequiredVES,
                                      @NonNull final VESLoaderStatus aLoaderStatus,
                                      @NonNull final ErrorList aLoadingErrors)
  {
    ValueEnforcer.notNull (aVESID, "VESID");
    ValueEnforcer.notNull (aLoaderStatus, "LoaderStatus");
    ValueEnforcer.notNull (aLoadingErrors, "LoadingErrors");

    final boolean bIsRoot = aLoaderStatus.isEmpty ();

    // resolve eventual pseudo version here
    final DVRCoordinate aStaticVESID;
    if (aVESID.getVersionObj ().isStaticVersion ())
      aStaticVESID = aVESID;
    else
    {
      if (!m_aConfig.isResolvePseudoVersions ())
      {
        aLoadingErrors.add (SingleError.builderError ()
                                       .errorText ("Failed to resolve the pseudo version in '" +
                                                   aVESID.getAsSingleID () +
                                                   "', because pseudo version resolution is disabled")
                                       .build ());
        return null;
      }

      aStaticVESID = resolvePseudoVersion (aVESID, null, m_aConfig.getPseudoVersionCheckDateTime ());
      if (aStaticVESID == null)
      {
        aLoadingErrors.add (SingleError.builderError ()
                                       .errorText ("Failed to resolve the pseudo version in '" +
                                                   aVESID.getAsSingleID () +
                                                   "'")
                                       .build ());
        return null;
      }

      if (LOGGER.isDebugEnabled ())
        LOGGER.debug ("Successfully resolved pseudo version in '" +
                      aVESID.getAsSingleID () +
                      "' to '" +
                      aStaticVESID.getAsSingleID () +
                      "'");
    }

    LOGGER.info ("Trying to read VESID " + aLoaderStatus.getDependencyChain (aStaticVESID) + " from repository");

    // Ensure the VESID is not yet in the loader chain
    if (aLoaderStatus.pushVESID (aStaticVESID).isFailure ())
    {
      // This is a circular dependency
      aLoadingErrors.add (SingleError.builderError ()
                                     .errorText ("The VESID '" +
                                                 aStaticVESID.getAsSingleID () +
                                                 "' is already being loaded. It seems like you have a circular dependency: " +
                                                 aLoaderStatus.getDependencyChain (aStaticVESID))
                                     .build ());
      if (bIsRoot)
        LOGGER.error ("Failed to load VESID '" + aStaticVESID.getAsSingleID () + "' from repository");
      return null;
    }

    LoadedVES ret = null;
    try
    {

      // Check if an explicit status is available
      final IValidationExecutorSetStatus aStatus;
      final RepoStorageKeyOfArtefact aRepoKeyStatus = RepoStorageKeyOfArtefact.of (aStaticVESID, FILE_EXT_STATUS);
      if (m_aRepo.exists (aRepoKeyStatus))
      {
        final IRepoStorageReadItem aRepoContentStatus = m_aRepo.read (aRepoKeyStatus);
        // it's okay, if it does not exist
        if (aRepoContentStatus != null)
        {
          // Read VES Status as XML
          final VesStatusType aVESStatus = new VESStatus1Marshaller ().setCollectErrors (aLoadingErrors)
                                                                      .read (new RepoStorageReadableResource (aRepoKeyStatus,
                                                                                                              aRepoContentStatus.getContent ()));
          if (aVESStatus == null)
          {
            // Error in Status XML - breaking error
            aLoadingErrors.add (SingleError.builderError ()
                                           .errorFieldName (aRepoKeyStatus.getPath ())
                                           .errorText ("Failed to read VES Status as XML.")
                                           .build ());
            return null;
          }

          // Convert JAXB data model to Java date model
          final ErrorList aStatusErrors = new ErrorList ();
          aStatus = VESStatus1Helper.convert (aVESStatus, aStatusErrors);
          if (aStatusErrors.isNotEmpty ())
          {
            // Invalid content of the Status XML - breaking error
            for (final IError aError : aStatusErrors)
              aLoadingErrors.add (SingleError.builder (aError).errorFieldName (aRepoKeyStatus.getPath ()).build ());
            return null;
          }
        }
        else
        {
          // Status is supposed to exist, but does not
          aStatus = ValidationExecutorSetStatus.createValidNow ();
        }
      }
      else
      {
        // Status does not exist
        aStatus = ValidationExecutorSetStatus.createValidNow ();
      }

      // Read VES content from repo
      final RepoStorageKeyOfArtefact aRepoKeyVES = RepoStorageKeyOfArtefact.of (aStaticVESID, FILE_EXT_VES);
      final IRepoStorageReadItem aRepoContentVES = m_aRepo.read (aRepoKeyVES);
      if (aRepoContentVES == null)
      {
        aLoadingErrors.add (SingleError.builderError ()
                                       .errorFieldName (aRepoKeyVES.getPath ())
                                       .errorText ("Failed to resolve provided VES from repository.")
                                       .build ());
        return null;
      }

      // Read VES as XML
      final VesType aVES = new VES1Marshaller ().setCollectErrors (aLoadingErrors)
                                                .read (new RepoStorageReadableResource (aRepoKeyVES,
                                                                                        aRepoContentVES.getContent ()));
      if (aVES == null)
      {
        // Error in XML
        aLoadingErrors.add (SingleError.builderError ()
                                       .errorFieldName (aRepoKeyVES.getPath ())
                                       .errorText ("Failed to read VES as XML.")
                                       .build ());
        return null;
      }

      // Now read into data model
      ret = _convertToLoadedVES (aStatus, aLoadingRequiredVES, aVES, aLoaderStatus, aLoadingErrors);
      return ret;
    }
    finally
    {
      aLoaderStatus.popVESID (aStaticVESID);
      if (bIsRoot)
        if (ret == null)
          LOGGER.error ("Failed to load VESID '" + aStaticVESID.getAsSingleID () + "' from repository");
        else
          LOGGER.info ("Successfully finished loading VESID '" + aStaticVESID.getAsSingleID () + "' from repository");
    }
  }

  /**
   * Load a required VES. It is loaded from the repository if it is contained there. Otherwise the
   * requirement resolver is asked, if one is present.
   *
   * @param aRequiredVES
   *        The requirement to load. May not be <code>null</code>.
   * @param aLoaderStatus
   *        The internal loader status to be used, to make sure no cycles etc. are contained
   * @param aLoadingErrors
   *        The loading error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if loading failed
   */
  @Nullable
  private LoadedVES _loadRequiredVES (final LoadedVES.@NonNull RequiredVES aRequiredVES,
                                      @NonNull final VESLoaderStatus aLoaderStatus,
                                      @NonNull final ErrorList aLoadingErrors)
  {
    final IVESRequirementResolver aRequirementResolver = m_aConfig.getRequirementResolver ();
    if (aRequirementResolver == null)
    {
      // Repository only - as before
      return _loadVESFromRepo (aRequiredVES.getRequiredVESID (), aRequiredVES, aLoaderStatus, aLoadingErrors);
    }

    // Is the VES contained in the repository?
    final DVRCoordinate aVESID = aRequiredVES.getRequiredVESID ();
    DVRCoordinate aStaticVESID = null;
    if (aVESID.getVersionObj ().isStaticVersion ())
      aStaticVESID = aVESID;
    else
      if (m_aConfig.isResolvePseudoVersions ())
        aStaticVESID = resolvePseudoVersion (aVESID, null, m_aConfig.getPseudoVersionCheckDateTime ());
    if (aStaticVESID != null && m_aRepo.exists (RepoStorageKeyOfArtefact.of (aStaticVESID, FILE_EXT_VES)))
      return _loadVESFromRepo (aStaticVESID, aRequiredVES, aLoaderStatus, aLoadingErrors);

    // Not in the repository - ask the resolver
    final IValidationExecutorSet <? extends IValidationSource> aResolvedVES = aRequirementResolver.resolveRequirement (aRequiredVES,
                                                                                                                       aLoadingErrors);
    if (aResolvedVES == null)
    {
      aLoadingErrors.add (SingleError.builderError ()
                                     .errorText ("The required VESID '" +
                                                 aVESID.getAsSingleID () +
                                                 "' is neither contained in the repository nor could it be resolved by the requirement resolver")
                                     .build ());
      return null;
    }

    LOGGER.info ("Resolved the required VESID '" +
                 aVESID.getAsSingleID () +
                 "' via the requirement resolver to the executor set '" +
                 aResolvedVES.getID ().getAsSingleID () +
                 "'");
    return LoadedVES.createForExecutorSet (aResolvedVES, aRequiredVES);
  }

  /**
   * Load the validation rules from the repository, identified by a VESID and apply the validation
   * rules onto the provided data to be validated. All loading errors are stored in the provided
   * error list.
   *
   * @param aVESID
   *        The VESID of the artefacts to load. Must not be <code>null</code>.
   * @param aValidationSource
   *        The data to be validated. Must not be <code>null</code>.
   * @param aContext
   *        The context of the validation run. Must not be <code>null</code>.
   * @param aLoadingErrors
   *        The loading error list to be filled. Contains only the loading errors - validation
   *        errors will be returned in a separate {@link ValidationResultList}. Must not be
   *        <code>null</code>.
   * @return <code>null</code> if loading the VES failed.
   * @since 13.0.0 (was a static method with the repository as first parameter)
   */
  @Nullable
  public VESValidationResult loadVESAndApplyValidation (@NonNull final DVRCoordinate aVESID,
                                                        @NonNull final IValidationSource aValidationSource,
                                                        @NonNull final ValidationContext aContext,
                                                        @NonNull final ErrorList aLoadingErrors)
  {
    ValueEnforcer.notNull (aVESID, "VESID");
    ValueEnforcer.notNull (aValidationSource, "ValidationSource");
    ValueEnforcer.notNull (aContext, "Context");
    ValueEnforcer.notNull (aLoadingErrors, "LoadingErrors");

    // Remember start date time
    final OffsetDateTime aStartDT = PDTFactory.getCurrentOffsetDateTime ();

    // load
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Start VES loading of '" + aVESID.getAsSingleID () + "'");

    final StopWatch aSWLoad = StopWatch.createdStarted ();
    final LoadedVES aLoadedVES = loadVESFromRepo (aVESID, aLoadingErrors);
    aSWLoad.stop ();
    if (aLoadedVES == null)
      return null;

    final Duration aLoadDuration = aSWLoad.getDuration ();
    if (aLoadDuration.compareTo (DURATION_WARN) > 0)
      LOGGER.warn ("Finished VES loading of '" + aVESID.getAsSingleID () + "' after " + aLoadDuration);

    // validate
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Start validation of '" + aVESID.getAsSingleID () + "'");

    final ValidationResultList aValidationResultList = new ValidationResultList (aValidationSource);
    aLoadedVES.applyValidation (aValidationSource, aValidationResultList, aContext);
    final Duration aValidateDuration = aValidationResultList.getValidationDuration ();
    if (aValidateDuration.compareTo (DURATION_WARN) > 0)
      LOGGER.warn ("Finished validation of '" + aVESID.getAsSingleID () + "' after " + aValidateDuration);

    // Collect all results
    return new VESValidationResult (aVESID,
                                    aValidationSource,
                                    aStartDT,
                                    aLoadDuration,
                                    aValidateDuration,
                                    aValidationResultList);
  }
}
