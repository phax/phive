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

import java.io.InputStream;
import java.math.RoundingMode;
import java.net.URI;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import javax.xml.XMLConstants;
import javax.xml.validation.Schema;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.w3c.dom.ls.LSResourceResolver;

import com.helger.annotation.Nonempty;
import com.helger.annotation.Nonnegative;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.numeric.BigHelper;
import com.helger.base.string.StringHelper;
import com.helger.base.timing.StopWatch;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.IRepoStorageBase;
import com.helger.diver.repo.IRepoStorageReadItem;
import com.helger.diver.repo.RepoStorageKey;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.RepoStorageReadableResource;
import com.helger.io.file.FilenameHelper;
import com.helger.io.misc.SizeHelper;
import com.helger.io.resource.IReadableResource;
import com.helger.io.resource.inmemory.ReadableResourceByteArray;
import com.helger.io.resource.inmemory.ReadableResourceInputStream;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.artefact.ValidationArtefact;
import com.helger.phive.api.executor.IValidationExecutor;
import com.helger.phive.ves.engine.load.catalog.EVESCatalogType;
import com.helger.phive.ves.engine.load.catalog.VESCatalog;
import com.helger.phive.ves.engine.load.catalog.VESCatalogEntry;
import com.helger.phive.ves.v10.VesResourceType;
import com.helger.phive.ves.v10.VesXmlPreconditionType;
import com.helger.phive.ves.v10.VesXsdCatalogItemPublicType;
import com.helger.phive.ves.v10.VesXsdCatalogItemSystemType;
import com.helger.phive.ves.v10.VesXsdType;
import com.helger.phive.xml.prerequisite.XPathPrerequisite;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.xsd.ValidationExecutorXSD;
import com.helger.phive.xml.zip.InMemoryZipContent;
import com.helger.xml.ls.SimpleLSResourceResolver;
import com.helger.xml.namespace.MapBasedNamespaceContext;
import com.helger.xml.schema.XMLSchemaCache;

/**
 * The default implementation of {@link IVESLoaderXSD} for XML Schema validation.
 *
 * @author Philip Helger
 */
public class DefaultVESLoaderXSD implements IVESLoaderXSD
{
  public static final String RESOURCE_TYPE_ZIP = "zip";
  public static final String FILE_EXT_ZIP = '.' + RESOURCE_TYPE_ZIP;
  public static final String RESOURCE_TYPE_XSD = "xsd";
  public static final String FILE_EXT_XSD = '.' + RESOURCE_TYPE_XSD;

  /** Default maximum unzipped size: 50 MB */
  public static final long DEFAULT_MAX_UNZIPPED_SIZE = InMemoryZipContent.DEFAULT_MAX_UNZIPPED_SIZE;
  /**
   * Default maximum number of entries of a ZIP file: 10.000
   *
   * @since 12.3.1
   */
  public static final int DEFAULT_MAX_ZIP_ENTRY_COUNT = InMemoryZipContent.DEFAULT_MAX_ZIP_ENTRY_COUNT;
  /**
   * By default external DTDs referenced from XML Schemas are not loaded.
   *
   * @since 12.5.0
   */
  public static final boolean DEFAULT_LOAD_EXTERNAL_DTDS = false;

  private static final byte [] EMPTY_DTD = {};
  private static final Logger LOGGER = LoggerFactory.getLogger (DefaultVESLoaderXSD.class);

  // Since 13.0.0 these are settings of the instance (were static before)
  private final AtomicLong m_aMaxUnzippedSize = new AtomicLong (DEFAULT_MAX_UNZIPPED_SIZE);
  private final AtomicInteger m_aMaxZipEntryCount = new AtomicInteger (DEFAULT_MAX_ZIP_ENTRY_COUNT);
  private final AtomicBoolean m_aLoadExternalDtds = new AtomicBoolean (DEFAULT_LOAD_EXTERNAL_DTDS);

  public DefaultVESLoaderXSD ()
  {}

  /**
   * @return The maximum allowed unzipped size in bytes. Defaults to
   *         {@link #DEFAULT_MAX_UNZIPPED_SIZE}.
   */
  @Nonnegative
  public final long getMaxUnzippedSize ()
  {
    return m_aMaxUnzippedSize.get ();
  }

  /**
   * Set the maximum allowed unzipped size in bytes. This is a safeguard against ZIP bomb attacks.
   *
   * @param nMaxUnzippedSize
   *        The maximum unzipped size in bytes. Must be &gt; 0.
   * @return this for chaining
   */
  @NonNull
  public final DefaultVESLoaderXSD setMaxUnzippedSize (@Nonnegative final long nMaxUnzippedSize)
  {
    ValueEnforcer.isGT0 (nMaxUnzippedSize, "MaxUnzippedSize");
    m_aMaxUnzippedSize.set (nMaxUnzippedSize);
    return this;
  }

  /**
   * @return The maximum allowed number of entries of a ZIP file. Defaults to
   *         {@link #DEFAULT_MAX_ZIP_ENTRY_COUNT}.
   * @since 12.3.1
   */
  @Nonnegative
  public final int getMaxZipEntryCount ()
  {
    return m_aMaxZipEntryCount.get ();
  }

  /**
   * Set the maximum allowed number of entries of a ZIP file. This is a safeguard against ZIP files
   * with a huge number of (small) entries, because all entries are kept in memory.
   *
   * @param nMaxZipEntryCount
   *        The maximum number of entries. Must be &gt; 0.
   * @return this for chaining
   * @since 12.3.1
   */
  @NonNull
  public final DefaultVESLoaderXSD setMaxZipEntryCount (@Nonnegative final int nMaxZipEntryCount)
  {
    ValueEnforcer.isGT0 (nMaxZipEntryCount, "MaxZipEntryCount");
    m_aMaxZipEntryCount.set (nMaxZipEntryCount);
    return this;
  }

  /**
   * @return <code>true</code> if external DTDs referenced via a <code>DOCTYPE</code> in XML Schemas
   *         are loaded, <code>false</code> if they are replaced by an empty DTD. Defaults to
   *         {@link #DEFAULT_LOAD_EXTERNAL_DTDS}.
   * @since 12.5.0
   */
  public final boolean isLoadExternalDtds ()
  {
    return m_aLoadExternalDtds.get ();
  }

  /**
   * Define whether external DTDs referenced via a <code>DOCTYPE</code> in XML Schemas should be
   * loaded or not. If they are not loaded, an empty DTD is used instead, so that declarations of
   * the external DTD (e.g. entities) are not available. Remote DTDs are additionally subject to the
   * allowed remote schemes of {@link SimpleLSResourceResolver}, which allows none by default.
   *
   * @param bLoadExternalDtds
   *        <code>true</code> to load external DTDs, <code>false</code> to ignore them.
   * @return this for chaining
   * @since 12.5.0
   */
  @NonNull
  public final DefaultVESLoaderXSD setLoadExternalDtds (final boolean bLoadExternalDtds)
  {
    m_aLoadExternalDtds.set (bLoadExternalDtds);
    return this;
  }

  /**
   * Create the resource resolver used to resolve the XML Schemas referenced by the main XML Schema.
   * Catalog entries have precedence, followed by the entries of the ZIP file (if any) and finally
   * the default resolution. Public IDs are not used for catalog lookups. External DTDs are replaced
   * by an empty DTD, unless {@link #isLoadExternalDtds()} is <code>true</code>.
   *
   * @param aCatalogEntries
   *        The catalog entries to use. May not be <code>null</code> but maybe empty.
   * @param aZIPContent
   *        The ZIP content, if the resource type is a ZIP file. May be <code>null</code>.
   * @param aResourceLoader
   *        The loader for the catalog resources. May not be <code>null</code>.
   * @return The new resource resolver. Never <code>null</code>.
   */
  @NonNull
  private LSResourceResolver _createResourceResolver (@NonNull final VESCatalog aCatalogEntries,
                                                      @Nullable final InMemoryZipContent aZIPContent,
                                                      @NonNull final IVESResourceLoader aResourceLoader)
  {
    return new SimpleLSResourceResolver ()
    {
      @Override
      protected IReadableResource internalResolveResource (@NonNull @Nonempty final String sType,
                                                           @Nullable final String sNamespaceURI,
                                                           @Nullable final String sPublicId,
                                                           @Nullable final String sSystemId,
                                                           @Nullable final String sBaseURI) throws Exception
      {
        // DTDs referenced via a DOCTYPE have the type "http://www.w3.org/TR/REC-xml"
        if (XMLConstants.XML_DTD_NS_URI.equals (sType) && !isLoadExternalDtds ())
        {
          LOGGER.info ("Ignoring the external DTD '" +
                       sSystemId +
                       "' referenced from '" +
                       sBaseURI +
                       "' - using an empty DTD instead");
          return new ReadableResourceByteArray (StringHelper.getNotNull (sSystemId), EMPTY_DTD);
        }

        // type is "http://www.w3.org/2001/XMLSchema"
        final String sRelativeSystemId;
        if (sSystemId == null)
          sRelativeSystemId = null;
        else
        {
          // Remove the filename from the base
          String sBasePath = sBaseURI == null ? "" : FilenameHelper.getPath (URI.create (sBaseURI).getPath ());
          // Avoid double slash
          if (!StringHelper.endsWith (sBasePath, '/'))
            sBasePath += '/';
          sRelativeSystemId = FilenameHelper.getCleanPath (sBasePath + sSystemId);
        }

        if (LOGGER.isDebugEnabled ())
          LOGGER.debug ("  Trying to resolve '" +
                        sNamespaceURI +
                        "' and '" +
                        sPublicId +
                        "' and '" +
                        sSystemId +
                        "' / '" +
                        sRelativeSystemId +
                        "' and '" +
                        sBaseURI +
                        "'");

        // Catalog has precedence
        if (aCatalogEntries.isNotEmpty ())
        {
          // Check public entries first
          if (StringHelper.isNotEmpty (sNamespaceURI))
          {
            final VESCatalogEntry aEntry = aCatalogEntries.findEntryByUri (sNamespaceURI);
            if (aEntry != null)
            {
              final DVRCoordinate aTargetVESID = aEntry.getRepoStorageKey ().getCoordinate ();

              // Load referenced catalog resource
              final IRepoStorageReadItem aLoadedCatalogRes = aResourceLoader.loadResource (aTargetVESID,
                                                                                           "." + RESOURCE_TYPE_XSD);
              if (aLoadedCatalogRes != null)
              {
                if (LOGGER.isDebugEnabled ())
                  LOGGER.debug ("  Successfully resolved namespace URI '" +
                                sNamespaceURI +
                                "' to Catalog Entry pointing to '" +
                                aTargetVESID.getAsSingleID () +
                                "'");
                return new ReadableResourceInputStream (sRelativeSystemId,
                                                        aLoadedCatalogRes.getContent ().getInputStream ());
              }
              LOGGER.warn ("  Failed to resolve Catalog Entry pointing to '" + aTargetVESID.getAsSingleID () + "'");
            }
            else
            {
              // Will be resolved otherwise
              if (LOGGER.isDebugEnabled ())
                LOGGER.debug ("  Found no Catalog Entry for namespace URI '" + sNamespaceURI + "'");
            }
          }

          // Public IDs are not used: XML Schema imports and includes never provide one. They only
          // occur for DTDs referenced via a DOCTYPE, which are handled above

          if (StringHelper.isNotEmpty (sSystemId))
          {
            final VESCatalogEntry aEntry = aCatalogEntries.findEntryBySystemID (sSystemId);
            if (aEntry != null)
            {
              final DVRCoordinate aTargetVESID = aEntry.getRepoStorageKey ().getCoordinate ();

              // Load referenced catalog resource
              final IRepoStorageReadItem aLoadedCatalogRes = aResourceLoader.loadResource (aTargetVESID,
                                                                                           "." + RESOURCE_TYPE_XSD);
              if (aLoadedCatalogRes != null)
              {
                LOGGER.info ("  Successfully resolved System ID '" +
                             sSystemId +
                             "' to Catalog Entry pointing to '" +
                             aTargetVESID.getAsSingleID () +
                             "'");
                return new ReadableResourceInputStream (sRelativeSystemId,
                                                        aLoadedCatalogRes.getContent ().getInputStream ());
              }
              LOGGER.warn ("  Failed to resolve Catalog Entry pointing to '" + aTargetVESID.getAsSingleID () + "'");
            }
            else
            {
              // Will be resolved otherwise
              if (LOGGER.isDebugEnabled ())
                LOGGER.debug ("  Found no Catalog Entry for System ID '" + sSystemId + "'");
            }
          }
        }

        if (aZIPContent != null && StringHelper.isNotEmpty (sRelativeSystemId))
        {
          // Matches in ZIP are the default
          final InputStream aZIPResolved = aZIPContent.getEntryInputStream (sRelativeSystemId);
          if (aZIPResolved != null)
          {
            if (LOGGER.isDebugEnabled ())
              LOGGER.debug ("  Successfully resolved '" + sRelativeSystemId + "' to ZIP file content");
            return new ReadableResourceInputStream (sRelativeSystemId, aZIPResolved);
          }
          LOGGER.warn ("  Failed to resolve System ID '" + sRelativeSystemId + "' in ZIP content");
        }

        LOGGER.warn ("  Failed to resolve '" +
                     sNamespaceURI +
                     "' and '" +
                     sPublicId +
                     "' and '" +
                     sSystemId +
                     "' / '" +
                     sRelativeSystemId +
                     "' and '" +
                     sBaseURI +
                     "'");
        return super.internalResolveResource (sType, sNamespaceURI, sPublicId, sSystemId, sBaseURI);
      }
    };
  }

  @Nullable
  private static Schema _parseSchema (@NonNull final LSResourceResolver aResResolver,
                                      @NonNull final IReadableResource aRes,
                                      @NonNull final String sErrorFieldName,
                                      @NonNull final ErrorList aErrorList)
  {
    try
    {
      // Never null
      return new XMLSchemaCache (aResResolver).getSchema (aRes);
    }
    catch (final IllegalArgumentException | IllegalStateException ex)
    {
      // Parse error, unresolvable reference etc.
      final Throwable aCause = ex.getCause () != null ? ex.getCause () : ex;
      aErrorList.add (SingleError.builderError ()
                                 .errorFieldName (sErrorFieldName)
                                 .errorText ("Failed to read the XML Schema: " + aCause.getMessage ())
                                 .linkedException (ex)
                                 .build ());
      return null;
    }
  }

  @NonNull
  public IValidationExecutor <IValidationSourceXML> loadXSD (@NonNull final IRepoStorageBase aRepo,
                                                             @NonNull final VesXsdType aXSD,
                                                             final LoadedVES.@Nullable RequiredVES aLoadingRequiredVES,
                                                             @NonNull final ErrorList aErrorList,
                                                             @NonNull final IVESResourceLoader aResourceLoader)
  {
    ValueEnforcer.notNull (aRepo, "Repo");
    ValueEnforcer.notNull (aXSD, "XSD");
    ValueEnforcer.notNull (aErrorList, "ErrorList");
    ValueEnforcer.notNull (aResourceLoader, "AsyncLoader");

    final RepoStorageKey aXSDKey = VESLoaderHelper.createRepoStorageKey (aXSD.getResource (), aErrorList);
    if (aXSDKey == null)
      return null;

    // Read referenced Item
    final IRepoStorageReadItem aXSDItem = aRepo.read (aXSDKey);
    if (aXSDItem == null)
    {
      aErrorList.add (SingleError.builderError ()
                                 .errorFieldName (aXSDKey.getPath ())
                                 .errorText ("Failed to load XSD artifact from repository")
                                 .build ());
      return null;
    }

    // Read catalog items (if any)
    final VESCatalog aCatalogEntries = new VESCatalog ();
    if (aXSD.getCatalog () != null)
    {
      for (final Object aItem : aXSD.getCatalog ().getPublicOrSystem ())
      {
        final VESCatalogEntry aEntry;
        final VesResourceType aCatalogResource;
        final EVESCatalogType eType;
        final String sID;
        if (aItem instanceof final VesXsdCatalogItemPublicType aPublic)
        {
          eType = EVESCatalogType.PUBLIC;
          sID = aPublic.getUri ();
          aCatalogResource = aPublic.getResource ();
        }
        else
        {
          final VesXsdCatalogItemSystemType aSystem = (VesXsdCatalogItemSystemType) aItem;
          eType = EVESCatalogType.SYSTEM;
          sID = aSystem.getId ();
          aCatalogResource = aSystem.getResource ();
        }
        final RepoStorageKeyOfArtefact aCatalogKey = VESLoaderHelper.createRepoStorageKey (aCatalogResource,
                                                                                           aErrorList);
        if (aCatalogKey == null)
          return null;
        aEntry = new VESCatalogEntry (eType, sID, aCatalogKey);

        // Catalog entries are always loaded as XML Schemas
        final String sCatalogResourceType = aCatalogResource.getType ();
        if (!RESOURCE_TYPE_XSD.equals (sCatalogResourceType))
        {
          aErrorList.add (SingleError.builderError ()
                                     .errorFieldName (aEntry.getID ())
                                     .errorText ("The catalog item '" +
                                                 aEntry.getID () +
                                                 "' must reference a resource of type '" +
                                                 RESOURCE_TYPE_XSD +
                                                 "' but references type '" +
                                                 sCatalogResourceType +
                                                 "'")
                                     .build ());
          return null;
        }

        if (aCatalogEntries.addEntry (aEntry).isUnchanged ())
        {
          aErrorList.add (SingleError.builderError ()
                                     .errorFieldName (aEntry.getID ())
                                     .errorText ("Another catalog item with the same identifier '" +
                                                 aEntry.getID () +
                                                 "' is already present")
                                     .build ());
          return null;
        }
      }
    }

    // Check for precondition
    final VesXmlPreconditionType aPrecondition = aXSD.getPrecondition ();
    XPathPrerequisite aPrerequisite = null;
    if (aPrecondition != null)
    {
      final MapBasedNamespaceContext aNSCtx = new MapBasedNamespaceContext ();
      if (!VESLoaderHelper.internalWrapNamespaceList (aXSD.getNamespaces (), aNSCtx, aErrorList))
        return null;
      aPrerequisite = VESLoaderHelper.internalCreatePrerequisite (aPrecondition, aNSCtx, aErrorList);
      if (aPrerequisite == null)
        return null;
    }

    // Optionally override the validation type specific "stop on error" default
    final boolean bStopOnError = aXSD.isStopOnError () != null ? aXSD.isStopOnError ().booleanValue ()
                                                               : EValidationType.XSD.isStopValidationOnError ();

    // Readable resource from repository content
    final IReadableResource aRepoRes = new RepoStorageReadableResource (aXSDKey, aXSDItem.getContent ());

    final StopWatch aSW = StopWatch.createdStarted ();
    final ValidationExecutorXSD aExecutorXSD;
    final String sResourceType = aXSD.getResource ().getType ();
    switch (sResourceType)
    {
      case RESOURCE_TYPE_XSD:
      {
        // Indicate a potential error
        if (StringHelper.isNotEmpty (aXSD.getMain ()))
        {
          aErrorList.add (SingleError.builderWarn ()
                                     .errorText ("XSD resource type '" +
                                                 sResourceType +
                                                 "' does not use the 'main' element")
                                     .build ());
        }

        // Always use the own resolver (catalog entries and DTD handling) and parse it now, so that
        // errors are reported when loading
        final LSResourceResolver aResResolver = _createResourceResolver (aCatalogEntries, null, aResourceLoader);
        final Schema aSchema = _parseSchema (aResResolver, aRepoRes, aXSDKey.getPath (), aErrorList);
        if (aSchema == null)
        {
          // Error was already added
          return null;
        }

        aExecutorXSD = new ValidationExecutorXSD (new ValidationArtefact (EValidationType.XSD, aRepoRes),
                                                  () -> aSchema,
                                                  aPrerequisite,
                                                  bStopOnError,
                                                  aPrerequisite == null ? null : aPrerequisite.getNamespaceContext ());
        break;
      }
      case RESOURCE_TYPE_ZIP:
      {
        final String sMainUnified = InMemoryZipContent.getUnifiedPath (aXSD.getMain ());
        if (StringHelper.isEmpty (sMainUnified))
        {
          aErrorList.add (SingleError.builderError ()
                                     .errorText ("XSD resource type '" +
                                                 sResourceType +
                                                 "' requires the 'main' element to be provided!")
                                     .build ());
          return null;
        }

        // Read ZIP file as a whole
        final long nSourceLen = aXSDItem.getContent ().getLength ();
        // XSD ZIPs are not nested
        final InMemoryZipContent aZIPContent = InMemoryZipContent.readZip (aRepoRes.getInputStream (),
                                                                           getMaxUnzippedSize (),
                                                                           getMaxZipEntryCount (),
                                                                           "XSD resource type '" + sResourceType + "'",
                                                                           aErrorList);
        if (aZIPContent == null)
        {
          // Error was already added
          return null;
        }
        final long nUnzippedLen = aZIPContent.getTotalUncompressedBytes ();
        final boolean bFoundMain = aZIPContent.containsEntry (sMainUnified);

        if (!bFoundMain)
        {
          // Make sure that the reference "main" object exists
          aErrorList.add (SingleError.builderError ()
                                     .errorText ("XSD resource type '" +
                                                 sResourceType +
                                                 "' does not contain the main element '" +
                                                 sMainUnified +
                                                 "'")
                                     .build ());
          return null;
        }

        final SizeHelper aSH = SizeHelper.getSizeHelperOfLocale (Locale.ROOT);
        LOGGER.info ("Loaded ZIP with " +
                     aSH.getAsMatching (nSourceLen) +
                     " with " +
                     aZIPContent.getEntryCount () +
                     " entries; unzipped size is " +
                     aSH.getAsMatching (nUnzippedLen) +
                     " bytes (~" +
                     BigHelper.getDividedBigDecimal (nUnzippedLen * 100, nSourceLen, 2, RoundingMode.HALF_UP) +
                     "%)");

        // Use a specific Resource Resolver to load entries from the catalog or from within the ZIP
        // file
        final LSResourceResolver aResResolver = _createResourceResolver (aCatalogEntries, aZIPContent, aResourceLoader);

        // Now create the parsed XML Schema using a ResourceResolver and an
        // InputStream based on the Main file of the ZIP
        final ReadableResourceInputStream aRes = new ReadableResourceInputStream (sMainUnified,
                                                                                  aZIPContent.getEntryInputStream (sMainUnified));
        final Schema aSchema = _parseSchema (aResResolver, aRes, aXSDKey.getPath () + sMainUnified, aErrorList);
        if (aSchema == null)
        {
          // Error was already added
          return null;
        }

        aExecutorXSD = new ValidationExecutorXSD (new ValidationArtefact (EValidationType.XSD, aRepoRes),
                                                  () -> aSchema,
                                                  aPrerequisite,
                                                  bStopOnError,
                                                  aPrerequisite == null ? null : aPrerequisite.getNamespaceContext ());
        break;
      }
      default:
      {
        aErrorList.add (SingleError.builderError ()
                                   .errorText ("Unsupported XSD resource type '" + sResourceType + "' found")
                                   .build ());
        return null;
      }
    }

    aSW.stop ();
    LOGGER.info ("Loaded ValidationExecutorXSD using resource type '" +
                 sResourceType +
                 "' and path '" +
                 aXSDKey.getPath () +
                 "' in " +
                 aSW.getMillis () +
                 "ms");
    return aExecutorXSD;
  }
}
