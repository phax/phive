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
import java.util.Locale;
import java.util.Set;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathExpression;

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
import com.helger.collection.commons.CommonsLinkedHashMap;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.datetime.helper.PDTFactory;
import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.api.version.DVRVersionException;
import com.helger.diver.repo.IRepoStorageReadItem;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.RepoStorageReadableResource;
import com.helger.diver.repo.toc.IRepoStorageWithToc;
import com.helger.io.resource.IReadableResource;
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
import com.helger.phive.ves.v10.VesErrorLevelType;
import com.helger.phive.ves.v10.VesMetadataType;
import com.helger.phive.ves.v10.VesNamespaceListType;
import com.helger.phive.ves.v10.VesNamespaceType;
import com.helger.phive.ves.v10.VesOutputType;
import com.helger.phive.ves.v10.VesPartialRequiresType;
import com.helger.phive.ves.v10.VesRequiresType;
import com.helger.phive.ves.v10.VesResourceType;
import com.helger.phive.ves.v10.VesStatusType;
import com.helger.phive.ves.v10.VesType;
import com.helger.phive.ves.v10.VesXmlPartialType;
import com.helger.phive.ves.v10.VesXmlPreconditionType;
import com.helger.phive.xml.schematron.CustomErrorDetails;
import com.helger.phive.xml.xsd.XSDPartialContext;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.xpath.XPathHelper;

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

  /**
   * Metadata keys starting with this prefix are reserved for phive. They are loaded like all other
   * keys - their treatment is up to the application.
   *
   * @since 12.5.0
   */
  public static final String METADATA_KEY_RESERVED_PREFIX = "ves-";

  /**
   * The maximum length of a metadata key. Same as for SMP custom properties.
   *
   * @since 12.5.0
   */
  public static final int METADATA_KEY_MAX_LEN = 256;

  /**
   * The maximum length of a metadata value. Same as for SMP custom properties.
   *
   * @since 12.5.0
   */
  public static final int METADATA_VALUE_MAX_LEN = 256;

  public static final boolean DEFAULT_USE_EAGER_REQUIREMENT_LOADING = false;
  public static final boolean DEFAULT_RESOLVE_PSEUDO_VERSIONS = true;

  private static final Logger LOGGER = LoggerFactory.getLogger (VESLoader.class);
  private static final Duration DURATION_WARN = Duration.ofMillis (500);

  private final SimpleReadWriteLock m_aRWLock = new SimpleReadWriteLock ();
  private final IRepoStorageWithToc m_aRepo;
  @GuardedBy ("m_aRWLock")
  private IVESLoaderXSD m_aLoaderXSD = new DefaultVESLoaderXSD ();
  @GuardedBy ("m_aRWLock")
  private IVESLoaderSchematron m_aLoaderSchematron = new DefaultVESLoaderSchematron ();
  @GuardedBy ("m_aRWLock")
  private IVESLoaderEdifact m_aLoaderEdifact = null;
  @GuardedBy ("m_aRWLock")
  private boolean m_bUseEagerRequirementLoading = DEFAULT_USE_EAGER_REQUIREMENT_LOADING;
  @GuardedBy ("m_aRWLock")
  private boolean m_bResolvePseudoVersions = DEFAULT_RESOLVE_PSEUDO_VERSIONS;
  @GuardedBy ("m_aRWLock")
  private IVESRequirementResolver m_aRequirementResolver;

  public VESLoader (@NonNull final IRepoStorageWithToc aRepo)
  {
    ValueEnforcer.notNull (aRepo, "Repo");
    m_aRepo = aRepo;
  }

  /**
   * @return The XSD loader to be used. May be <code>null</code>.
   */
  @Nullable
  public IVESLoaderXSD getLoaderXSD ()
  {
    return m_aRWLock.readLockedGet (() -> m_aLoaderXSD);
  }

  /**
   * Set the XSD loader to be used.
   *
   * @param aLoader
   *        The loader to be used. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public VESLoader setLoaderXSD (@Nullable final IVESLoaderXSD aLoader)
  {
    m_aRWLock.writeLocked (() -> m_aLoaderXSD = aLoader);
    return this;
  }

  /**
   * @return The Schematron loader to be used. May be <code>null</code>.
   */
  @Nullable
  public IVESLoaderSchematron getLoaderSchematron ()
  {
    return m_aRWLock.readLockedGet (() -> m_aLoaderSchematron);
  }

  /**
   * Set the Schematron loader to be used.
   *
   * @param aLoader
   *        The loader to be used. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public VESLoader setLoaderSchematron (@Nullable final IVESLoaderSchematron aLoader)
  {
    m_aRWLock.writeLocked (() -> m_aLoaderSchematron = aLoader);
    return this;
  }

  /**
   * @return The Edifact loader to be used. May be <code>null</code>.
   */
  @Nullable
  public IVESLoaderEdifact getLoaderEdifact ()
  {
    return m_aRWLock.readLockedGet (() -> m_aLoaderEdifact);
  }

  /**
   * Set the Edifact loader to be used.
   *
   * @param aLoader
   *        The loader to be used. May be <code>null</code>.
   * @return this for chaining
   */
  @NonNull
  public VESLoader setLoaderEdifact (@Nullable final IVESLoaderEdifact aLoader)
  {
    m_aRWLock.writeLocked (() -> m_aLoaderEdifact = aLoader);
    return this;
  }

  /**
   * @return <code>true</code> if eager requirement loading is enabled, <code>false</code> if lazy
   *         loading is enabled.
   */
  public boolean isUseEagerRequirementLoading ()
  {
    return m_aRWLock.readLockedBoolean (() -> m_bUseEagerRequirementLoading);
  }

  /**
   * User eager or lazy loading of dependent resources.
   *
   * @param b
   *        <code>true</code> for eager loading, <code>false</code> for lazy loading
   * @return this for chaining
   */
  @NonNull
  public VESLoader setUseEagerRequirementLoading (final boolean b)
  {
    m_aRWLock.writeLocked (() -> m_bUseEagerRequirementLoading = b);
    return this;
  }

  /**
   * @return <code>true</code> if pseudo versions should be resolved, <code>false</code> otherwise.
   *         The default is {@link #DEFAULT_RESOLVE_PSEUDO_VERSIONS}
   * @since 9.2.1
   */
  @NonNull
  public boolean isResolvePseudoVersions ()
  {
    return m_aRWLock.readLockedBoolean (() -> m_bResolvePseudoVersions);
  }

  /**
   * Enable or disable the resolution of pseudo versions.
   *
   * @param b
   *        <code>true</code> to enable it, <code>false</code> to disable it
   * @return this for chaining
   * @since 9.2.1
   */
  @NonNull
  public VESLoader setResolvePseudoVersions (@NonNull final boolean b)
  {
    m_aRWLock.writeLocked (() -> m_bResolvePseudoVersions = b);
    return this;
  }

  /**
   * @return The resolver for requirements that are not contained in the repository. May be
   *         <code>null</code>.
   * @since 12.4.0
   */
  @Nullable
  public IVESRequirementResolver getRequirementResolver ()
  {
    return m_aRWLock.readLockedGet (() -> m_aRequirementResolver);
  }

  /**
   * Set the resolver for <code>requires</code> and <code>partialRequires</code> that are not
   * contained in the repository. It is only called, if the repository contains no VES for the
   * required VESID (after resolving a pseudo version).
   *
   * @param aRequirementResolver
   *        The resolver to use. May be <code>null</code> to only load requirements from the
   *        repository.
   * @return this for chaining
   * @since 12.4.0
   */
  @NonNull
  public VESLoader setRequirementResolver (@Nullable final IVESRequirementResolver aRequirementResolver)
  {
    m_aRWLock.writeLocked (() -> m_aRequirementResolver = aRequirementResolver);
    return this;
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
      return m_aRWLock.writeLockedGet ( () -> {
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
      m_aRWLock.writeLocked ( () -> {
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

  static void internalWrapNamespaceList (@Nullable final VesNamespaceListType aNamespaces,
                                         @NonNull final MapBasedNamespaceContext aNSCtx)
  {
    if (aNamespaces != null)
      for (final VesNamespaceType aNamespace : aNamespaces.getNamespace ())
      {
        final String sPrefix = aNamespace.getPrefix ();
        if (aNamespace.isOverwrite ())
        {
          // Simply overwrite
          aNSCtx.addMapping (sPrefix, aNamespace.getUri ());
        }
        else
        {
          // Error in case it already exists
          if (aNSCtx.getNamespaceURI (sPrefix).length () > 0)
            LOGGER.error ("The namespace prefix '" + sPrefix + "' is already mapped in the current namespace context");
          else
            aNSCtx.addMapping (sPrefix, aNamespace.getUri ());
        }
      }
  }

  /**
   * Create a new XPath object using the provided namespace context.
   *
   * @param aNSCtx
   *        The namespace context to use. May not be <code>null</code>.
   * @return A new XPath object. Never <code>null</code>.
   */
  @NonNull
  static XPath internalCreateXPath (@NonNull final MapBasedNamespaceContext aNSCtx)
  {
    final XPath ret = XPathHelper.createNewXPath ();
    ret.setNamespaceContext (aNSCtx);
    return ret;
  }

  /**
   * Convert the VES partial definition into a {@link XSDPartialContext}.
   *
   * @param aPartial
   *        The VES partial definition. May not be <code>null</code>.
   * @param aNSCtx
   *        The namespace context of the XPath expression. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if the definition is invalid
   */
  @Nullable
  static XSDPartialContext internalCreatePartialContext (@NonNull final VesXmlPartialType aPartial,
                                                         @NonNull final MapBasedNamespaceContext aNSCtx,
                                                         @NonNull final ErrorList aErrorList)
  {
    final String sXPath = StringHelper.trim (aPartial.getXpath ());
    if (StringHelper.isEmpty (sXPath))
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorText ("The 'partial' element must contain an XPath expression")
                                 .build ());
      return null;
    }

    try
    {
      return XSDPartialContext.builder ()
                              .xpath (sXPath, aNSCtx)
                              .minNodeCount (aPartial.getMinNodeCount ())
                              .maxNodeCount (aPartial.getMaxNodeCount ())
                              .build ();
    }
    catch (final IllegalArgumentException | IllegalStateException ex)
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorText ("The 'partial' element is invalid: " + ex.getMessage ())
                                 .linkedException (ex)
                                 .build ());
      return null;
    }
  }

  /**
   * Get the XPath expression of a VES precondition.
   *
   * @param aPrecondition
   *        The VES precondition. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if the precondition type is not supported or the expression is empty
   */
  @Nullable
  static String internalGetPreconditionXPath (@NonNull final VesXmlPreconditionType aPrecondition,
                                              @NonNull final ErrorList aErrorList)
  {
    if (!PRECONDITION_TYPE_XPATH.equals (aPrecondition.getType ()))
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorText ("The precondition type '" +
                                             aPrecondition.getType () +
                                             "' is not supported. Only '" +
                                             PRECONDITION_TYPE_XPATH +
                                             "' is supported.")
                                 .build ());
      return null;
    }

    final String ret = StringHelper.trim (aPrecondition.getValue ());
    if (StringHelper.isEmpty (ret))
    {
      aErrorList.add (SingleError.builderError ().errorText ("The precondition must contain an XPath expression").build ());
      return null;
    }
    return ret;
  }

  /**
   * Compile the XPath expression of a VES precondition.
   *
   * @param aPrecondition
   *        The VES precondition. May not be <code>null</code>.
   * @param aXPath
   *        The XPath object used to compile the XPath expression. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to be filled. May not be <code>null</code>.
   * @return <code>null</code> if the precondition is invalid
   */
  @Nullable
  static XPathExpression internalCreatePreconditionXPath (@NonNull final VesXmlPreconditionType aPrecondition,
                                                          @NonNull final XPath aXPath,
                                                          @NonNull final ErrorList aErrorList)
  {
    final String sXPath = internalGetPreconditionXPath (aPrecondition, aErrorList);
    if (sXPath == null)
      return null;

    try
    {
      return XPathHelper.createNewXPathExpression (aXPath, sXPath);
    }
    catch (final IllegalArgumentException ex)
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorText ("The precondition is invalid: " + ex.getMessage ())
                                 .linkedException (ex)
                                 .build ());
      return null;
    }
  }

  @NonNull
  private static MapBasedNamespaceContext _wrap (@Nullable final VesNamespaceListType aNamespaces)
  {
    final MapBasedNamespaceContext ret = new MapBasedNamespaceContext ();
    internalWrapNamespaceList (aNamespaces, ret);
    return ret;
  }

  @NonNull
  static EErrorLevel internalWrapErrorLevel (@NonNull final VesErrorLevelType e)
  {
    return switch (e)
    {
      case INFO -> EErrorLevel.INFO;
      case WARN -> EErrorLevel.WARN;
      case ERROR -> EErrorLevel.ERROR;
      default -> throw new IllegalStateException ("Unsupported error level " + e);
    };
  }

  private static LoadedVES.@NonNull OutputType _wrap (@Nullable final VesOutputType aOutput)
  {
    final LoadedVES.OutputType ret = new LoadedVES.OutputType ();
    if (aOutput != null)
      for (final VesCustomErrorType aCustomError : aOutput.getCustomError ())
      {
        ret.addCustomErrorLevel (aCustomError.getId (),
                                 new CustomErrorDetails (internalWrapErrorLevel (aCustomError.getLevel ()),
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
                                       @NonNull final ErrorList aLoadingErrors) throws VESLoadingException
  {
    return _convertToLoadedVES (aStatus, null, aSrcVes, aLoaderStatus, aLoadingErrors);
  }

  @NonNull
  private static DVRCoordinate _createVESIDUnchecked (@NonNull @Nonempty final String sGroupID,
                                                      @NonNull @Nonempty final String sArtifactID,
                                                      @NonNull @Nonempty final String sVersion,
                                                      @Nullable final String sClassifier)
  {
    try
    {
      return DVRCoordinate.create (sGroupID, sArtifactID, sVersion, sClassifier);
    }
    catch (final DVRVersionException ex)
    {
      throw new IllegalStateException (ex);
    }
  }

  /**
   * Check if the provided metadata key is valid or not. Valid keys have a length between 1 and
   * {@link #METADATA_KEY_MAX_LEN} and must only contain the characters a-z, A-Z, 0-9, dot, minus
   * or underscore. These are the same rules as for SMP custom property names.
   *
   * @param sKey
   *        The key to check. May be <code>null</code>.
   * @return <code>true</code> if the key is valid, <code>false</code> if not.
   * @since 12.5.0
   */
  public static boolean isValidMetadataKey (@Nullable final String sKey)
  {
    if (sKey == null)
      return false;
    final int nLen = sKey.length ();
    if (nLen == 0 || nLen > METADATA_KEY_MAX_LEN)
      return false;
    for (final char c : sKey.toCharArray ())
      if (!((c >= 'a' && c <= 'z') ||
            (c >= 'A' && c <= 'Z') ||
            (c >= '0' && c <= '9') ||
            c == '.' ||
            c == '-' ||
            c == '_'))
        return false;
    return true;
  }

  /**
   * Check if the provided metadata value is valid or not. Valid values have a length between 0 and
   * {@link #METADATA_VALUE_MAX_LEN} and must not contain newline characters ({@code \r},
   * {@code \n}) or the null character ({@code \0}). These are the same rules as for SMP custom
   * property values.
   *
   * @param sValue
   *        The value to check. May be <code>null</code>.
   * @return <code>true</code> if the value is valid, <code>false</code> if not.
   * @since 12.5.0
   */
  public static boolean isValidMetadataValue (@Nullable final String sValue)
  {
    if (sValue == null)
      return false;
    if (sValue.length () > METADATA_VALUE_MAX_LEN)
      return false;
    for (final char c : sValue.toCharArray ())
      if (c == '\r' || c == '\n' || c == '\0')
        return false;
    return true;
  }

  /**
   * Read the metadata entries of a VES. Values are trimmed before they are checked, keys are not.
   *
   * @param aSrcVes
   *        The source VES. May not be <code>null</code>.
   * @param aErrorList
   *        The error list to add errors to. May not be <code>null</code>.
   * @return <code>null</code> if at least one metadata entry is invalid.
   */
  @Nullable
  private static ICommonsOrderedMap <String, String> _readMetadata (@NonNull final VesType aSrcVes,
                                                                    @NonNull final ErrorList aErrorList)
  {
    final ICommonsOrderedMap <String, String> ret = new CommonsLinkedHashMap <> ();
    boolean bError = false;
    for (final VesMetadataType aSrcMetadata : aSrcVes.getMetadata ())
    {
      final String sKey = aSrcMetadata.getKey ();
      final String sValue = StringHelper.getNotNull (StringHelper.trim (aSrcMetadata.getValue ()));
      if (!isValidMetadataKey (sKey))
      {
        aErrorList.add (SingleError.builderError ()
                                   .errorText ("The 'metadata' key '" +
                                               sKey +
                                               "' is invalid. It must have 1 to " +
                                               METADATA_KEY_MAX_LEN +
                                               " characters and may only contain the characters a-z, A-Z, 0-9, dot, minus and underscore")
                                   .build ());
        bError = true;
      }
      else
        if (ret.containsKey (sKey))
        {
          aErrorList.add (SingleError.builderError ()
                                     .errorText ("The 'metadata' key '" + sKey + "' is contained more than once")
                                     .build ());
          bError = true;
        }
        else
          if (!isValidMetadataValue (sValue))
          {
            aErrorList.add (SingleError.builderError ()
                                       .errorText ("The value of the 'metadata' key '" +
                                                   sKey +
                                                   "' is invalid. It may have at most " +
                                                   METADATA_VALUE_MAX_LEN +
                                                   " characters and must not contain line breaks or the null character")
                                       .build ());
            bError = true;
          }
          else
          {
            // Keys starting with METADATA_KEY_RESERVED_PREFIX are loaded as well
            ret.put (sKey, sValue);
          }
    }
    return bError ? null : ret;
  }

  @Nullable
  private LoadedVES _convertToLoadedVES (@NonNull final IValidationExecutorSetStatus aStatus,
                                         final LoadedVES.@Nullable RequiredVES aLoadingRequiredVES,
                                         @NonNull final VesType aSrcVes,
                                         @NonNull final VESLoaderStatus aLoaderStatus,
                                         @NonNull final ErrorList aLoadingErrors) throws VESLoadingException
  {
    ValueEnforcer.notNull (aStatus, "Status");
    ValueEnforcer.notNull (aSrcVes, "VES");
    ValueEnforcer.notNull (aLoaderStatus, "LoaderStatus");
    ValueEnforcer.notNull (aLoadingErrors, "LoadingErrors");

    final EVESSyntax eSyntax = aSrcVes.getXsd () != null ? EVESSyntax.XSD
                                                         : !aSrcVes.getSchematron ().isEmpty () ? EVESSyntax.SCHEMATRON
                                                                                                : EVESSyntax.EDIFACT;

    final ICommonsOrderedMap <String, String> aMetadata = _readMetadata (aSrcVes, aLoadingErrors);
    if (aMetadata == null)
      return null;

    // Extract data
    final LoadedVES.Header aHeader = new LoadedVES.Header (_createVESIDUnchecked (aSrcVes.getGroupId (),
                                                                                  aSrcVes.getArtifactId (),
                                                                                  aSrcVes.getVersion (),
                                                                                  aSrcVes.getClassifier ()),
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
      final LoadedVES.RequiredVES aSrcRequiredVES = new LoadedVES.RequiredVES (_createVESIDUnchecked (aSrcReq.getGroupId (),
                                                                                                      aSrcReq.getArtifactId (),
                                                                                                      aSrcReq.getVersion (),
                                                                                                      aSrcReq.getClassifier ()),
                                                                               // Namespaces are only needed for
                                                                               // partial requirements
                                                                               new MapBasedNamespaceContext (),
                                                                               _wrap (aSrcReq.getOutput ()),
                                                                               aSrcReq.isStopOnError ());
      if (isUseEagerRequirementLoading ())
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
      final LoadedVES.RequiredVES aSrcRequiredVES = new LoadedVES.RequiredVES (_createVESIDUnchecked (aSrcPartialReq.getGroupId (),
                                                                                                      aSrcPartialReq.getArtifactId (),
                                                                                                      aSrcPartialReq.getVersion (),
                                                                                                      aSrcPartialReq.getClassifier ()),
                                                                               _wrap (aSrcPartialReq.getNamespaces ()),
                                                                               _wrap (aSrcPartialReq.getOutput ()),
                                                                               aSrcPartialReq.isStopOnError ());

      // The namespaces of the partial requirement are used for all XPath expressions
      final MapBasedNamespaceContext aNSCtx = aSrcRequiredVES.getNamespaceContext ();
      final XSDPartialContext aPartialContext = internalCreatePartialContext (aSrcPartialReq.getPartial (),
                                                                              aNSCtx,
                                                                              aLoadingErrors);
      if (aPartialContext == null)
        return null;

      String sPrerequisiteXPath = null;
      if (aSrcPartialReq.getPrecondition () != null)
      {
        // Compile once, to detect errors when loading
        if (internalCreatePreconditionXPath (aSrcPartialReq.getPrecondition (),
                                             internalCreateXPath (aNSCtx),
                                             aLoadingErrors) == null)
          return null;
        sPrerequisiteXPath = internalGetPreconditionXPath (aSrcPartialReq.getPrecondition (), aLoadingErrors);
      }

      final LoadedVES.PartialRequiredVES aPartialRequiredVES = new LoadedVES.PartialRequiredVES (aSrcRequiredVES,
                                                                                                 aPartialContext,
                                                                                                 sPrerequisiteXPath);
      if (isUseEagerRequirementLoading ())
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

    final IVESAsyncLoader aAsyncLoader = (aAsyncLoadVESID, sFileExt) -> {
      // Always eager loading

      final RepoStorageKeyOfArtefact aRepoKey = RepoStorageKeyOfArtefact.of (aAsyncLoadVESID, sFileExt);
      return m_aRepo.read (aRepoKey);
    };

    // Errors of the executor loaders are collected separately, so that a VES with a failed
    // validation layer is not returned with the remaining layers only
    final ErrorList aExecutorErrors = new ErrorList ();
    if (aSrcVes.getXsd () != null)
    {
      // XSD
      final IVESLoaderXSD aLoader = getLoaderXSD ();
      if (aLoader != null)
      {
        ret.addExecutor (aLoader.loadXSD (m_aRepo,
                                          aSrcVes.getXsd (),
                                          aLoadingRequiredVES,
                                          aExecutorErrors,
                                          aAsyncLoader));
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
        final IVESLoaderSchematron aLoader = getLoaderSchematron ();
        if (aLoader != null)
        {
          ret.addExecutors (aLoader.loadSchematrons (m_aRepo,
                                                     aSrcVes.getSchematron (),
                                                     aLoadingRequiredVES,
                                                     aExecutorErrors,
                                                     aAsyncLoader));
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
          final IVESLoaderEdifact aLoader = getLoaderEdifact ();
          if (aLoader != null)
          {
            ret.addExecutor (aLoader.loadEdifact (m_aRepo,
                                                  aSrcVes.getEdifact (),
                                                  aLoadingRequiredVES,
                                                  aExecutorErrors,
                                                  aAsyncLoader));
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
    final DVRCoordinate aVESID = _createVESIDUnchecked (aVES.getGroupId (),
                                                        aVES.getArtifactId (),
                                                        aVES.getVersion (),
                                                        aVES.getClassifier ());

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
      if (!isResolvePseudoVersions ())
      {
        LOGGER.error ("Failed to resolve pseudo version in '" +
                      aVESID.getAsSingleID () +
                      "' as pseudo version resolution is disabled");
        return null;
      }

      aStaticVESID = resolvePseudoVersion (aVESID, null, null);
      if (aStaticVESID == null)
      {
        LOGGER.error ("Failed to resolve pseudo version in '" + aVESID.getAsSingleID () + "'");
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
    final IVESRequirementResolver aRequirementResolver = getRequirementResolver ();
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
      if (isResolvePseudoVersions ())
        aStaticVESID = resolvePseudoVersion (aVESID, null, null);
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

  @NonNull
  static RepoStorageKeyOfArtefact createRepoStorageKey (@NonNull final VesResourceType aVRT)
  {
    // File extension must start with a dot
    return RepoStorageKeyOfArtefact.of (_createVESIDUnchecked (aVRT.getGroupId (),
                                                               aVRT.getArtifactId (),
                                                               aVRT.getVersion (),
                                                               aVRT.getClassifier ()), "." + aVRT.getType ());
  }

  /**
   * Load the validation rules from an external repository, identified by a VESID and apply the
   * validation rules onto the provided data to be validated. All errors occurring are stored in the
   * provided error list.
   *
   * @param aRepo
   *        Repository to load from. Must not be <code>null</code>.
   * @param aVESID
   *        The VESID of the artefacts to load. Must not be <code>null</code>.
   * @param aValidationSource
   *        The data to be validated. Must not be <code>null</code>.
   * @param aLoadingErrors
   *        The loading error list to be filled. Contains only the loading errors - validation
   *        errors will be returned in a separate {@link ValidationResultList}. Must not be
   *        <code>null</code>.
   * @return The validation result
   * @throws VESLoadingException
   *         If anything goes wrong
   */
  @NonNull
  public static VESValidationResult loadVESAndApplyValidation (@NonNull final IRepoStorageWithToc aRepo,
                                                               @NonNull final DVRCoordinate aVESID,
                                                               @NonNull final IValidationSource aValidationSource,
                                                               @NonNull final ErrorList aLoadingErrors) throws VESLoadingException
  {
    ValueEnforcer.notNull (aRepo, "RepoChain");
    ValueEnforcer.notNull (aVESID, "VESID");
    ValueEnforcer.notNull (aValidationSource, "ValidationSource");
    ValueEnforcer.notNull (aLoadingErrors, "LoadingErrors");

    // Remember start date time
    final OffsetDateTime aStartDT = PDTFactory.getCurrentOffsetDateTime ();

    // load
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Start VES loading of '" + aVESID.getAsSingleID () + "'");

    final StopWatch aSWLoad = StopWatch.createdStarted ();
    final LoadedVES aLoadedVES = new VESLoader (aRepo).setUseEagerRequirementLoading (true)
                                                      .loadVESFromRepo (aVESID, aLoadingErrors);
    aSWLoad.stop ();
    if (aLoadedVES == null)
    {
      throw new VESLoadingException ("Failed to load VES '" +
                                     aVESID.getAsSingleID () +
                                     "': " +
                                     StringImplode.imploder ()
                                                  .separator ("\n  ")
                                                  .source (aLoadingErrors, IError::getAsStringLocaleIndepdent)
                                                  .build ());
    }

    final Duration aLoadDuration = aSWLoad.getDuration ();
    if (aLoadDuration.compareTo (DURATION_WARN) > 0)
      LOGGER.warn ("Finished VES loading of '" + aVESID.getAsSingleID () + "' after " + aLoadDuration);

    // validate
    if (LOGGER.isDebugEnabled ())
      LOGGER.debug ("Start validation of '" + aVESID.getAsSingleID () + "'");

    final ValidationResultList aValidationResultList = new ValidationResultList (aValidationSource);
    aLoadedVES.applyValidation (aValidationSource, aValidationResultList, Locale.ENGLISH);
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
