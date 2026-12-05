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

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.repo.ERepoDeletable;
import com.helger.diver.repo.ERepoWritable;
import com.helger.diver.repo.RepoStorageContentByteArray;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.impl.RepoStorageInMemory;
import com.helger.phive.api.execute.ValidationContext;
import com.helger.phive.api.executor.IValidationExecutor;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.ves.v10.VesResourceType;
import com.helger.phive.ves.v10.VesXsdCatalogItemPublicType;
import com.helger.phive.ves.v10.VesXsdCatalogItemSystemType;
import com.helger.phive.ves.v10.VesXsdCatalogType;
import com.helger.phive.ves.v10.VesXsdType;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Test class for class {@link DefaultVESLoaderXSD} with catalog entries and the resource type
 * <code>xsd</code>.
 *
 * @author Philip Helger
 */
public final class DefaultVESLoaderXSDCatalogTest
{
  private static final String GROUP_ID = "com.helger.phive.test";
  private static final String COMMON_XSD_BODY = "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema' targetNamespace='urn:common'>" +
                                                "<xs:simpleType name='CommonType'>" +
                                                "<xs:restriction base='xs:string'><xs:enumeration value='ok' /></xs:restriction>" +
                                                "</xs:simpleType>" +
                                                "</xs:schema>";

  @Rule
  public final TemporaryFolder m_aTempFolder = new TemporaryFolder ();

  @NonNull
  private static String _mainXSD (@NonNull final String sSchemaLocation)
  {
    return "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema' xmlns:c='urn:common' targetNamespace='urn:main' elementFormDefault='qualified'>" +
           "<xs:import namespace='urn:common' schemaLocation='" +
           sSchemaLocation +
           "' />" +
           "<xs:element name='root' type='c:CommonType' />" +
           "</xs:schema>";
  }

  @NonNull
  private static VesResourceType _resource (@NonNull final String sArtifactID, @NonNull final String sType)
  {
    final VesResourceType ret = new VesResourceType ();
    ret.setGroupId (GROUP_ID);
    ret.setArtifactId (sArtifactID);
    ret.setVersion ("1.0");
    ret.setType (sType);
    return ret;
  }

  @NonNull
  private static VesXsdCatalogItemSystemType _system (@NonNull final String sID, @NonNull final String sType)
  {
    final VesXsdCatalogItemSystemType ret = new VesXsdCatalogItemSystemType ();
    ret.setId (sID);
    ret.setResource (_resource ("common", sType));
    return ret;
  }

  @NonNull
  private static VesXsdCatalogItemPublicType _public (@NonNull final String sUri)
  {
    final VesXsdCatalogItemPublicType ret = new VesXsdCatalogItemPublicType ();
    ret.setUri (sUri);
    ret.setResource (_resource ("common", DefaultVESLoaderXSD.RESOURCE_TYPE_XSD));
    return ret;
  }

  @Nullable
  private static IValidationExecutor <IValidationSourceXML> _load (@NonNull final DefaultVESLoaderXSD aLoader,
                                                                   @NonNull final String sMainXSD,
                                                                   @NonNull final String sCommonXSD,
                                                                   @NonNull final VesXsdCatalogType aCatalog,
                                                                   @NonNull final ErrorList aErrorList)
  {
    final RepoStorageInMemory aRepo = RepoStorageInMemory.createDefault ("test",
                                                                         ERepoWritable.WITH_WRITE,
                                                                         ERepoDeletable.WITHOUT_DELETE);
    assertTrue (aRepo.write (RepoStorageKeyOfArtefact.of (DVRCoordinate.parseOrNull (GROUP_ID + ":main:1.0"),
                                                          DefaultVESLoaderXSD.FILE_EXT_XSD),
                             RepoStorageContentByteArray.of (sMainXSD.getBytes (StandardCharsets.UTF_8))).isSuccess ());
    assertTrue (aRepo.write (RepoStorageKeyOfArtefact.of (DVRCoordinate.parseOrNull (GROUP_ID + ":common:1.0"),
                                                          DefaultVESLoaderXSD.FILE_EXT_XSD),
                             RepoStorageContentByteArray.of (sCommonXSD.getBytes (StandardCharsets.UTF_8)))
                     .isSuccess ());

    final VesXsdType aXSD = new VesXsdType ();
    aXSD.setResource (_resource ("main", DefaultVESLoaderXSD.RESOURCE_TYPE_XSD));
    aXSD.setCatalog (aCatalog);

    return aLoader.loadXSD (aRepo,
                            aXSD,
                            null,
                            aErrorList,
                            (aCoord, sFileExt) -> aRepo.read (RepoStorageKeyOfArtefact.of (aCoord, sFileExt)));
  }

  @NonNull
  private static ValidationResult _validate (@NonNull final IValidationExecutor <IValidationSourceXML> aExecutor,
                                             @NonNull final String sValue)
  {
    final IValidationSourceXML aSource = ValidationSourceXML.create ("test",
                                                                     DOMReader.readXMLDOM ("<root xmlns='urn:main'>" +
                                                                                           sValue +
                                                                                           "</root>"));
    return aExecutor.applyValidation (aSource, ValidationContext.createDefault (Locale.ROOT));
  }

  private static void _assertResolved (@Nullable final IValidationExecutor <IValidationSourceXML> aExecutor,
                                       @NonNull final ErrorList aErrorList)
  {
    assertNotNull (aErrorList.toString (), aExecutor);
    assertTrue (aErrorList.toString (), aErrorList.containsNoError ());
    assertFalse (aErrorList.toString (), aErrorList.toString ().contains ("missing support for catalog entries"));

    // Valid according to the imported type
    ValidationResult aResult = _validate (aExecutor, "ok");
    assertTrue (aResult.getErrorList ().toString (), aResult.getErrorList ().containsNoError ());

    // Invalid according to the imported type - proves that the imported XSD is used
    aResult = _validate (aExecutor, "bad");
    assertTrue (aResult.getErrorList ().toString (), aResult.getErrorList ().containsAtLeastOneError ());
  }

  @Test
  public void testSystemIDNormalised ()
  {
    // "./common.xsd" in the XSD matches "common.xsd" in the catalog
    final VesXsdCatalogType aCatalog = new VesXsdCatalogType ();
    aCatalog.addPublicOrSystem (_system ("common.xsd", DefaultVESLoaderXSD.RESOURCE_TYPE_XSD));

    final ErrorList aErrorList = new ErrorList ();
    _assertResolved (_load (new DefaultVESLoaderXSD (),
                            _mainXSD ("./common.xsd"),
                            COMMON_XSD_BODY,
                            aCatalog,
                            aErrorList), aErrorList);
  }

  @Test
  public void testPublic ()
  {
    // The schema location does not exist - the namespace URI is used
    final VesXsdCatalogType aCatalog = new VesXsdCatalogType ();
    aCatalog.addPublicOrSystem (_public ("urn:common"));

    final ErrorList aErrorList = new ErrorList ();
    _assertResolved (_load (new DefaultVESLoaderXSD (),
                            _mainXSD ("does-not-exist.xsd"),
                            COMMON_XSD_BODY,
                            aCatalog,
                            aErrorList), aErrorList);
  }

  @Test
  public void testWrongResourceType ()
  {
    final VesXsdCatalogType aCatalog = new VesXsdCatalogType ();
    aCatalog.addPublicOrSystem (_system ("common.xsd", DefaultVESLoaderXSD.RESOURCE_TYPE_ZIP));

    final ErrorList aErrorList = new ErrorList ();
    assertNull (_load (new DefaultVESLoaderXSD (), _mainXSD ("common.xsd"), COMMON_XSD_BODY, aCatalog, aErrorList));
    assertTrue (aErrorList.toString (),
                aErrorList.toString ().contains ("must reference a resource of type 'xsd' but references type 'zip'"));
  }

  @Test
  public void testDuplicateSystemIDNormalised ()
  {
    final VesXsdCatalogType aCatalog = new VesXsdCatalogType ();
    aCatalog.addPublicOrSystem (_system ("common.xsd", DefaultVESLoaderXSD.RESOURCE_TYPE_XSD));
    aCatalog.addPublicOrSystem (_system ("./common.xsd", DefaultVESLoaderXSD.RESOURCE_TYPE_XSD));

    final ErrorList aErrorList = new ErrorList ();
    assertNull (_load (new DefaultVESLoaderXSD (), _mainXSD ("common.xsd"), COMMON_XSD_BODY, aCatalog, aErrorList));
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("is already present"));
  }

  @Test
  public void testPublicIDOfDTDIgnored () throws IOException
  {
    // An imported XSD with a DOCTYPE provides a public ID - it must not lead to a warning
    final File aDTD = m_aTempFolder.newFile ("test.dtd");
    Files.writeString (aDTD.toPath (), "<!ELEMENT xs:schema ANY>", StandardCharsets.UTF_8);
    final String sCommonXSD = "<!DOCTYPE xs:schema PUBLIC \"-//phive//DTD test//EN\" \"" +
                              aDTD.toURI ().toString () +
                              "\">" +
                              COMMON_XSD_BODY;

    final VesXsdCatalogType aCatalog = new VesXsdCatalogType ();
    aCatalog.addPublicOrSystem (_public ("urn:common"));

    final ErrorList aErrorList = new ErrorList ();
    _assertResolved (_load (new DefaultVESLoaderXSD (), _mainXSD ("common.xsd"), sCommonXSD, aCatalog, aErrorList),
                     aErrorList);
    assertTrue (aErrorList.toString (), aErrorList.isEmpty ());
  }

  @Test
  public void testExternalDTDNotLoadedByDefault () throws IOException
  {
    // A broken local DTD - it only harms if it is loaded
    final File aDTD = m_aTempFolder.newFile ("broken.dtd");
    Files.writeString (aDTD.toPath (), "THIS IS NOT A DTD <<<", StandardCharsets.UTF_8);
    final String sCommonXSD = "<!DOCTYPE xs:schema SYSTEM \"" + aDTD.toURI ().toString () + "\">" + COMMON_XSD_BODY;

    final VesXsdCatalogType aCatalog = new VesXsdCatalogType ();
    aCatalog.addPublicOrSystem (_public ("urn:common"));

    // Default: the DTD is not loaded
    assertFalse (new DefaultVESLoaderXSD ().isLoadExternalDtds ());
    ErrorList aErrorList = new ErrorList ();
    _assertResolved (_load (new DefaultVESLoaderXSD (), _mainXSD ("common.xsd"), sCommonXSD, aCatalog, aErrorList),
                     aErrorList);

    // Explicitly enabled: the broken DTD is loaded and the XML Schema cannot be read
    aErrorList = new ErrorList ();
    assertNull (_load (new DefaultVESLoaderXSD ().setLoadExternalDtds (true),
                       _mainXSD ("common.xsd"),
                       sCommonXSD,
                       aCatalog,
                       aErrorList));
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("Failed to read the XML Schema"));
  }

  @Test
  public void testExternalDTDNotLoadedWithoutCatalog () throws IOException
  {
    final File aDTD = m_aTempFolder.newFile ("broken.dtd");
    Files.writeString (aDTD.toPath (), "THIS IS NOT A DTD <<<", StandardCharsets.UTF_8);
    final String sMainXSD = "<!DOCTYPE xs:schema SYSTEM \"" +
                            aDTD.toURI ().toString () +
                            "\">" +
                            "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema' targetNamespace='urn:main' elementFormDefault='qualified'>" +
                            "<xs:element name='root' type='xs:string' />" +
                            "</xs:schema>";

    // Without catalog entries
    final ErrorList aErrorList = new ErrorList ();
    final IValidationExecutor <IValidationSourceXML> aExecutor = _load (new DefaultVESLoaderXSD (),
                                                                        sMainXSD,
                                                                        COMMON_XSD_BODY,
                                                                        new VesXsdCatalogType (),
                                                                        aErrorList);
    assertNotNull (aErrorList.toString (), aExecutor);
    assertTrue (aErrorList.toString (), aErrorList.containsNoError ());
    final ValidationResult aResult = _validate (aExecutor, "ok");
    assertTrue (aResult.getErrorList ().toString (), aResult.getErrorList ().containsNoError ());
  }

  @Test
  public void testInvalidXSD ()
  {
    final String sBrokenXSD = "<xs:schema xmlns:xs='http://www.w3.org/2001/XMLSchema'><xs:element name='root' type='xs:unknown' /></xs:schema>";

    // Without catalog entries
    ErrorList aErrorList = new ErrorList ();
    assertNull (_load (new DefaultVESLoaderXSD (), sBrokenXSD, COMMON_XSD_BODY, new VesXsdCatalogType (), aErrorList));
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("Failed to read the XML Schema"));

    // With catalog entries
    final VesXsdCatalogType aCatalog = new VesXsdCatalogType ();
    aCatalog.addPublicOrSystem (_public ("urn:common"));
    aErrorList = new ErrorList ();
    assertNull (_load (new DefaultVESLoaderXSD (), sBrokenXSD, COMMON_XSD_BODY, aCatalog, aErrorList));
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("Failed to read the XML Schema"));

    // Broken imported XML Schema
    aErrorList = new ErrorList ();
    assertNull (_load (new DefaultVESLoaderXSD (), _mainXSD ("common.xsd"), "not an XML Schema", aCatalog, aErrorList));
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("Failed to read the XML Schema"));
  }
}
