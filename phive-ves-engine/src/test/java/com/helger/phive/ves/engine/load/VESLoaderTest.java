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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.Month;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.junit.BeforeClass;
import org.junit.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.base.io.stream.StreamHelper;
import com.helger.base.state.ESuccess;
import com.helger.base.string.StringHelper;
import com.helger.cache.regex.RegExHelper;
import com.helger.collection.commons.ICommonsList;
import com.helger.collection.commons.ICommonsOrderedMap;
import com.helger.datetime.helper.PDTFactory;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.api.version.DVRVersionException;
import com.helger.diver.repo.ERepoDeletable;
import com.helger.diver.repo.ERepoWritable;
import com.helger.diver.repo.IRepoStorage;
import com.helger.diver.repo.RepoStorageContentByteArray;
import com.helger.diver.repo.RepoStorageKeyOfArtefact;
import com.helger.diver.repo.impl.RepoStorageInMemory;
import com.helger.diver.repo.toc.IRepoStorageWithToc;
import com.helger.io.file.FilenameHelper;
import com.helger.io.resource.ClassPathResource;
import com.helger.io.resource.IReadableResource;
import com.helger.io.resource.inmemory.ReadableResourceString;
import com.helger.phive.api.execute.ValidationContext;
import com.helger.phive.api.executor.IValidationExecutor;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatus;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.source.IValidationSource;
import com.helger.phive.ves.engine.load.VESLoader.VESLoaderStatus;
import com.helger.phive.ves.model.v1.VES1Marshaller;
import com.helger.phive.ves.v10.VesType;
import com.helger.phive.xml.partial.ValidationExecutorPartial;
import com.helger.phive.xml.schematron.CustomErrorDetails;
import com.helger.phive.xml.schematron.ValidationExecutorSchematron;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.phive.xml.xsd.ValidationExecutorXSD;
import com.helger.xml.serialize.read.DOMReader;

public final class VESLoaderTest
{
  private static final Logger LOGGER = LoggerFactory.getLogger (VESLoaderTest.class);
  private static IRepoStorageWithToc s_aRepoStorage;

  private static void _addResource (@NonNull final IRepoStorage aRepo,
                                    @NonNull final DVRCoordinate aVESID,
                                    @NonNull @Nonempty final IReadableResource aRulesPayload)
  {
    // Create StorageKey
    final String sFileExt = "." + FilenameHelper.getExtension (aRulesPayload.getPath ());
    final RepoStorageKeyOfArtefact aKey = RepoStorageKeyOfArtefact.of (aVESID, sFileExt);

    // Read in the ves file from resources
    final byte [] aData = StreamHelper.getAllBytes (aRulesPayload);
    assertNotNull (aData);

    if (aRepo.exists (aKey))
      throw new IllegalStateException ("The key '" + aKey.getPath () + "' is already in the Repo");

    // Write data to InMemoryRepo
    final ESuccess eSuccess = aRepo.write (aKey, RepoStorageContentByteArray.of (aData));
    assertNotNull (eSuccess);
    assertTrue (eSuccess.isSuccess ());
  }

  private static void _addVES (@NonNull final IRepoStorageWithToc aRepo,
                               @NonNull @Nonempty final IReadableResource aVesPayload)
  {
    final ErrorList aErrorList = new ErrorList ();

    // Read VES as XML
    final VesType aVES = new VES1Marshaller ().setCollectErrors (aErrorList).read (aVesPayload);
    assertNotNull (aVES);

    // Convert to loaded VES - checking that it is okay
    final LoadedVES aLoadedVES = new VESLoader (aRepo,
                                                VESLoaderConfig.builder ().useEagerRequirementLoading (false).build ())
                                                                                                                       .convertToLoadedVES (ValidationExecutorSetStatus.createValidNow (),
                                                                                                                                            aVES,
                                                                                                                                            new VESLoaderStatus (),
                                                                                                                                            aErrorList);
    assertNotNull (aLoadedVES);
    assertEquals (aErrorList.getAllFailures ().toString (), 0, aErrorList.size ());

    // Take VESID from the inside
    _addResource (aRepo, aLoadedVES.getHeader ().getVESID (), aVesPayload);
  }

  @BeforeClass
  public static void beforeClass () throws DVRVersionException
  {
    // Create an InMemoryRepo. Name it, enable write and delete.
    final RepoStorageInMemory aInMemoryRepo = RepoStorageInMemory.createDefault ("unittest-local",
                                                                                 ERepoWritable.WITH_WRITE,
                                                                                 ERepoDeletable.WITH_DELETE);

    // test1
    {
      // Upload XSD #1
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "mini", "1.0"),
                    new ClassPathResource ("ves/test1/mini.xsd"));
      // Upload XSD VES #1
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/xsd.ves"));

      // Upload SCH #1
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "mini-sch1", "2023.8"),
                    new ClassPathResource ("ves/test1/mini1.sch"));
      // Upload SCH #2
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "mini-sch2", "2023.8"),
                    new ClassPathResource ("ves/test1/mini2.sch"));
      // Upload SCH VES #1
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/sch1.ves"));
      // Upload SCH VES #2 with XSD requires
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/sch2.ves"));
      // Upload SCH VES #3 with SCH requires
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/sch3.ves"));
      // Upload SCH #3 status
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "test_sch", "3.0"),
                    new ClassPathResource ("ves/test1/sch3.status"));
      // Upload SCH VES #4 with snapshot version
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/sch4-snapshot.ves"));
      // Upload XSD VES with stopOnError="false"
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/xsd-nostop.ves"));
      // Upload SCH VES with stopOnError="true"
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/sch-stop.ves"));
      // Upload SCH for partial validation
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "mini-sch-partial", "2023.8"),
                    new ClassPathResource ("ves/test1/mini-partial.sch"));
      // Upload SCH VES with partial validation
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/sch-partial.ves"));
      // Upload SCH VES with invalid partial validation - not via _addVES as it does not load
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "test_sch_partial_invalid", "1.0"),
                    new ClassPathResource ("ves/test1/sch-partial-invalid.ves"));
      // Upload SCH VES with a time zone
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "mini-sch-timezone", "1.0"),
                    new ClassPathResource ("ves/test1/mini-timezone.sch"));
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/sch-timezone.ves"));
      // Upload SCH VES with an unknown time zone - not via _addVES as it does not load
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "test_sch_timezone_invalid", "1.0"),
                    new ClassPathResource ("ves/test1/sch-timezone-invalid.ves"));
      // Upload XSD VES with preconditions
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/xsd-precondition-true.ves"));
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/xsd-precondition-false.ves"));
      // Upload XSD VES with invalid precondition - not via _addVES as it does not load
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "xsd-precondition-invalid", "1.0"),
                    new ClassPathResource ("ves/test1/xsd-precondition-invalid.ves"));
      // Upload SCH VES with unsupported engine - not via _addVES as it does not load
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "sch-engine-unsupported", "1.0"),
                    new ClassPathResource ("ves/test1/sch-engine-unsupported.ves"));
      // Upload SCH VES where one of two Schematrons fails - not via _addVES as it does not load
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "sch-one-layer-failed", "1.0"),
                    new ClassPathResource ("ves/test1/sch-one-layer-failed.ves"));
      // Upload VES with invalid metadata - not via _addVES as it does not load
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "metadata-invalid", "1.0"),
                    new ClassPathResource ("ves/test1/metadata-invalid.ves"));
      // VES whose status has an invalid replacement
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test1/status-replacement-invalid.ves"));
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test", "status-replacement-invalid", "1.0"),
                    new ClassPathResource ("ves/test1/status-replacement-invalid.status"));
    }

    // test2
    {
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test2", "UBL-xsdrt", "2.1"),
                    new ClassPathResource ("ves/test2/UBL-2.1-xsdrt.zip"));
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test2/xsd.ves"));
    }

    // test3
    {
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test3", "mini", "1.0"),
                    new ClassPathResource ("ves/test3/mini.xsd"));
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test3/xsd1.ves"));
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test3/xsd2.ves"));
    }

    // test7 - diamond requirements
    {
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test7/c.ves"));
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test7/b.ves"));
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test7/a.ves"));
    }

    // test5 - deprecated versions
    {
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test5", "mini", "1.0"),
                    new ClassPathResource ("ves/test5/mini.xsd"));
      // No status
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test5/xsd-1.0.ves"));
      // Deprecated and expired
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test5/xsd-1.1.ves"));
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test5", "xsd", "1.1"),
                    new ClassPathResource ("ves/test5/xsd-1.1.status"));
      // Deprecated without validity period
      _addVES (aInMemoryRepo, new ClassPathResource ("ves/test5/xsd-2.0.ves"));
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("com.helger.phive.test5", "xsd", "2.0"),
                    new ClassPathResource ("ves/test5/xsd-2.0.status"));
    }

    // test4 - Peppol BIS Billing Invoice inside an SBDH
    {
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("org.oasis-open", "ubl-xsdrt", "2.1"),
                    new ClassPathResource ("ves/test2/UBL-2.1-xsdrt.zip"));
      _addVES (aInMemoryRepo, new ClassPathResource ("external/test4/ubl-invoice-2.1.ves"));

      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("eu.peppol.bis3", "cen-en16931-ubl", "2026.5"),
                    new ClassPathResource ("external/test4/CEN-EN16931-UBL.xslt"));
      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("eu.peppol.bis3", "peppol-en16931-ubl", "2026.5"),
                    new ClassPathResource ("external/test4/PEPPOL-EN16931-UBL.xslt"));
      _addVES (aInMemoryRepo, new ClassPathResource ("external/test4/peppol-bis-invoice-2026.5.ves"));

      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("un.unece.uncefact", "sbdh-xsd", "1.3"),
                    new ClassPathResource ("external/test4/sbdh-1.3.zip"));
      _addVES (aInMemoryRepo, new ClassPathResource ("external/test4/sbdh-1.3.ves"));

      _addResource (aInMemoryRepo,
                    DVRCoordinate.create ("org.peppol.bis3.sbdh-envelope", "envelope-rules", "2026.5"),
                    new ClassPathResource ("external/test4/PeppolBIS-Envelope-Rules.xslt"));
      _addVES (aInMemoryRepo, new ClassPathResource ("external/test4/peppol-sbdh-invoice-2026.5.ves"));
    }

    // No chain needed - use repo as is
    s_aRepoStorage = aInMemoryRepo;
  }

  @Test
  public void testPseudoVersionOldest ()
  {
    final ErrorList aLoadingErrors = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch:oldest"),
                                                                              aLoadingErrors);
    assertNotNull (aLoaded);
    assertEquals ("com.helger.phive.test:test_sch:1", aLoaded.getHeader ().getVESID ().getAsSingleID ());
  }

  @Test
  public void testPseudoVersionLatestReleaseActive ()
  {
    final ErrorList aLoadingErrors = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch:latest-release-active"),
                                                                              aLoadingErrors);
    assertNotNull (aLoaded);
    assertEquals ("com.helger.phive.test:test_sch:2", aLoaded.getHeader ().getVESID ().getAsSingleID ());
  }

  @Test
  public void testPseudoVersionLatestActive ()
  {
    final ErrorList aLoadingErrors = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch:latest-active"),
                                                                              aLoadingErrors);
    assertNotNull (aLoaded);
    assertEquals ("com.helger.phive.test:test_sch:4-SNAPSHOT", aLoaded.getHeader ().getVESID ().getAsSingleID ());
  }

  @Test
  public void testPseudoVersionLatestRelease ()
  {
    final ErrorList aLoadingErrors = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch:latest-release"),
                                                                              aLoadingErrors);
    assertNotNull (aLoaded);
    assertEquals ("com.helger.phive.test:test_sch:3", aLoaded.getHeader ().getVESID ().getAsSingleID ());
  }

  @Test
  public void testPseudoVersionLatest ()
  {
    final ErrorList aLoadingErrors = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch:latest"),
                                                                              aLoadingErrors);
    assertNotNull (aLoaded);
    assertEquals ("com.helger.phive.test:test_sch:4-SNAPSHOT", aLoaded.getHeader ().getVESID ().getAsSingleID ());
  }

  @Test
  public void testPseudoVersionActiveIgnoresDeprecated ()
  {
    final DVRCoordinate aLatest = DVRCoordinate.parseOrNull ("com.helger.phive.test5:xsd:latest");
    final DVRCoordinate aLatestActive = DVRCoordinate.parseOrNull ("com.helger.phive.test5:xsd:latest-active");
    final DVRCoordinate aLatestReleaseActive = DVRCoordinate.parseOrNull ("com.helger.phive.test5:xsd:latest-release-active");

    // Deprecated versions are considered by "latest"
    assertEquals ("com.helger.phive.test5:xsd:2",
                  VESLoaderPseudoVersionResolver.resolvePseudoVersion (s_aRepoStorage, aLatest, null, null)
                                                .getAsSingleID ());

    // 2.0 is deprecated, 1.1 is deprecated and expired
    assertEquals ("com.helger.phive.test5:xsd:1",
                  VESLoaderPseudoVersionResolver.resolvePseudoVersion (s_aRepoStorage, aLatestActive, null, null)
                                                .getAsSingleID ());
    assertEquals ("com.helger.phive.test5:xsd:1",
                  VESLoaderPseudoVersionResolver.resolvePseudoVersion (s_aRepoStorage, aLatestReleaseActive, null, null)
                                                .getAsSingleID ());

    // 1.1 is within its validity period at that point in time, but still deprecated
    final OffsetDateTime aCheckDT = PDTFactory.createOffsetDateTimeUTC (2023, Month.JUNE, 1);
    assertEquals ("com.helger.phive.test5:xsd:1",
                  VESLoaderPseudoVersionResolver.resolvePseudoVersion (s_aRepoStorage, aLatestActive, null, aCheckDT)
                                                .getAsSingleID ());

    final ErrorList aLoadingErrors = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (aLatestActive, aLoadingErrors);
    assertNotNull (aLoaded);
    assertEquals ("com.helger.phive.test5:xsd:1", aLoaded.getHeader ().getVESID ().getAsSingleID ());
  }

  @Test
  public void test1LoadXSD1 ()
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test:test_xsd:1.0");
    final IValidationSourceXML aValidationSource = ValidationSourceXML.create (new ClassPathResource ("ves/test1/mini-valid.xml"));
    assertNotNull (aValidationSource.getNode ());

    final ErrorList aErrorList = new ErrorList ();
    final ValidationResultList aValidationResultList = new VESLoader (s_aRepoStorage).loadVESAndApplyValidation (aVESID,
                                                                                                                 aValidationSource,
                                                                                                                 ValidationContext.createDefault (),
                                                                                                                 aErrorList)
                                                                                     .getValidationResultList ();
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());

    assertNotNull (aValidationResultList);
    assertEquals (1, aValidationResultList.size ());
    assertTrue (aValidationResultList.get (0).getErrorList ().toString (),
                aValidationResultList.get (0).getErrorList ().containsNoError ());
  }

  @Test
  public void test1LoadSCH1 ()
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch:1.0");
    final IValidationSourceXML aValidationSource = ValidationSourceXML.create (new ClassPathResource ("ves/test1/mini-valid.xml"));
    assertNotNull (aValidationSource.getNode ());

    final ErrorList aErrorList = new ErrorList ();
    final ValidationResultList aValidationResultList = new VESLoader (s_aRepoStorage).loadVESAndApplyValidation (aVESID,
                                                                                                                 aValidationSource,
                                                                                                                 ValidationContext.createDefault (),
                                                                                                                 aErrorList)
                                                                                     .getValidationResultList ();
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());

    assertNotNull (aValidationResultList);
    assertEquals (1, aValidationResultList.size ());
    assertTrue (aValidationResultList.get (0).getErrorList ().toString (),
                aValidationResultList.get (0).getErrorList ().containsNoError ());
  }

  @Test
  public void test1LoadSCH2Valid ()
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch:2.0");
    final IValidationSourceXML aValidationSource = ValidationSourceXML.create (new ClassPathResource ("ves/test1/mini-valid.xml"));
    assertNotNull (aValidationSource.getNode ());

    final ErrorList aErrorList = new ErrorList ();
    final ValidationResultList aValidationResultList = new VESLoader (s_aRepoStorage).loadVESAndApplyValidation (aVESID,
                                                                                                                 aValidationSource,
                                                                                                                 ValidationContext.createDefault (),
                                                                                                                 aErrorList)
                                                                                     .getValidationResultList ();
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());

    assertNotNull (aValidationResultList);
    assertEquals (2, aValidationResultList.size ());
    assertTrue (aValidationResultList.get (0).getErrorList ().toString (),
                aValidationResultList.get (0).getErrorList ().containsNoError ());
    assertTrue (aValidationResultList.get (1).getErrorList ().toString (),
                aValidationResultList.get (1).getErrorList ().containsNoError ());
  }

  @Test
  public void test1LoadSCH3Valid ()
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch:3.0");
    final IValidationSourceXML aValidationSource = ValidationSourceXML.create (new ClassPathResource ("ves/test1/mini-valid.xml"));
    assertNotNull (aValidationSource.getNode ());

    final ErrorList aErrorList = new ErrorList ();
    final ValidationResultList aValidationResultList = new VESLoader (s_aRepoStorage).loadVESAndApplyValidation (aVESID,
                                                                                                                 aValidationSource,
                                                                                                                 ValidationContext.createDefault (),
                                                                                                                 aErrorList)
                                                                                     .getValidationResultList ();
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());

    assertNotNull (aValidationResultList);
    assertEquals (3, aValidationResultList.size ());
    assertTrue (aValidationResultList.get (0).getErrorList ().toString (),
                aValidationResultList.get (0).getErrorList ().containsNoError ());
    assertTrue (aValidationResultList.get (1).getErrorList ().toString (),
                aValidationResultList.get (1).getErrorList ().containsNoError ());
    assertTrue (aValidationResultList.get (2).getErrorList ().toString (),
                aValidationResultList.get (2).getErrorList ().containsNoError ());
  }

  @Test
  public void testXsdStopOnErrorDefaultTrue ()
  {
    // No "stopOnError" attribute -> XSD validation type default is "stop"
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test:test_xsd:1.0");

    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (aVESID, aErrorList);
    assertNotNull (aLoaded);
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());

    final ICommonsList <IValidationExecutor <IValidationSource>> aExecutors = aLoaded.createVES ().getAllExecutors ();
    assertEquals (1, aExecutors.size ());
    assertTrue (aExecutors.get (0).isStopValidationOnError ());
  }

  @Test
  public void testXsdStopOnErrorOverrideFalse ()
  {
    // "stopOnError=false" overrides the XSD validation type default of "stop"
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test:test_xsd_nostop:1.0");

    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (aVESID, aErrorList);
    assertNotNull (aLoaded);
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());

    final ICommonsList <IValidationExecutor <IValidationSource>> aExecutors = aLoaded.createVES ().getAllExecutors ();
    assertEquals (1, aExecutors.size ());
    assertFalse (aExecutors.get (0).isStopValidationOnError ());
  }

  @Test
  public void testSchStopOnErrorDefaultFalse ()
  {
    // No "stopOnError" attribute -> Schematron validation type default is "continue"
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch:1.0");

    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (aVESID, aErrorList);
    assertNotNull (aLoaded);
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());

    final ICommonsList <IValidationExecutor <IValidationSource>> aExecutors = aLoaded.createVES ().getAllExecutors ();
    assertEquals (1, aExecutors.size ());
    assertFalse (aExecutors.get (0).isStopValidationOnError ());
  }

  @Test
  public void testSchStopOnErrorOverrideTrue ()
  {
    // "stopOnError=true" overrides the Schematron validation type default of "continue"
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch_stop:1.0");

    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (aVESID, aErrorList);
    assertNotNull (aLoaded);
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());

    final ICommonsList <IValidationExecutor <IValidationSource>> aExecutors = aLoaded.createVES ().getAllExecutors ();
    assertEquals (1, aExecutors.size ());
    assertTrue (aExecutors.get (0).isStopValidationOnError ());
  }

  @NonNull
  private static ValidationResultList _validatePartial (@NonNull final String sType, @NonNull final String sParts)
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch_partial:1.0");
    final IValidationSourceXML aValidationSource = ValidationSourceXML.create (null,
                                                                               DOMReader.readXMLDOM ("<envelope xmlns='urn:env' xmlns:a='urn:a'><header><type>" +
                                                                                                     sType +
                                                                                                     "</type></header>" +
                                                                                                     sParts +
                                                                                                     "</envelope>"));
    final ErrorList aErrorList = new ErrorList ();
    final ValidationResultList ret = new VESLoader (s_aRepoStorage).loadVESAndApplyValidation (aVESID,
                                                                                               aValidationSource,
                                                                                               ValidationContext.createDefault (),
                                                                                               aErrorList)
                                                                   .getValidationResultList ();
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());
    assertNotNull (ret);
    assertEquals (1, ret.size ());
    return ret;
  }

  @Test
  public void testSchPartial ()
  {
    final String sValidPart = "<a:root><a:a>Hallo</a:a></a:root>";
    final String sInvalidPart = "<a:root><a:b>Hallo</a:b></a:root>";

    // Executor is wrapped
    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch_partial:1.0"),
                                                                              aErrorList);
    assertNotNull (aLoaded);
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());
    final ICommonsList <IValidationExecutor <IValidationSource>> aExecutors = aLoaded.createVES ().getAllExecutors ();
    assertEquals (1, aExecutors.size ());
    assertEquals (ValidationExecutorPartial.class, aExecutors.get (0).getClass ());
    // Schematron default is kept
    assertFalse (aExecutors.get (0).isStopValidationOnError ());

    // One valid part
    ValidationResultList aResults = _validatePartial ("a", sValidPart);
    assertTrue (aResults.getAllErrors ().toString (), aResults.containsNoError ());

    // Two parts, one invalid
    aResults = _validatePartial ("a", sValidPart + sInvalidPart);
    assertEquals (aResults.getAllErrors ().toString (), 1, aResults.getAllErrors ().size ());
    assertTrue (aResults.getAllErrors ().getFirstOrNull ().getErrorText (Locale.ROOT).contains ("'a' is missing"));

    // No part
    aResults = _validatePartial ("a", "");
    assertEquals (aResults.getAllErrors ().toString (), 1, aResults.getAllErrors ().size ());
    assertTrue (aResults.getAllErrors ().getFirstOrNull ().getErrorText (Locale.ROOT).contains ("minimum number"));

    // Too many parts
    aResults = _validatePartial ("a", sValidPart + sValidPart + sValidPart);
    assertEquals (aResults.getAllErrors ().toString (), 1, aResults.getAllErrors ().size ());
    assertTrue (aResults.getAllErrors ().getFirstOrNull ().getErrorText (Locale.ROOT).contains ("maximum number"));

    // Precondition not fulfilled
    aResults = _validatePartial ("b", sInvalidPart);
    assertTrue (aResults.get (0).getValidity ().isNotApplicable ());
    assertTrue (aResults.getAllErrors ().toString (), aResults.containsNoError ());
  }

  @Test
  public void testSchPartialInvalid ()
  {
    // min node count > max node count
    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch_partial_invalid:1.0"),
                                                                              aErrorList);
    if (aLoaded != null)
      aLoaded.createVES ();
    assertTrue (aErrorList.toString (), aErrorList.containsAtLeastOneError ());
  }

  @Test
  public void testSchTimeZone ()
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch_timezone:1.0");

    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (aVESID, aErrorList);
    assertNotNull (aLoaded);
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());
    final ICommonsList <IValidationExecutor <IValidationSource>> aExecutors = aLoaded.createVES ().getAllExecutors ();
    assertEquals (1, aExecutors.size ());
    final IValidationExecutor <?> aExecutor = aExecutors.get (0);
    assertTrue (aExecutor instanceof ValidationExecutorSchematron);
    assertEquals (ZoneId.of ("Asia/Riyadh"), ((ValidationExecutorSchematron) aExecutor).getTimeZone ());

    // The Schematron requires the offset of Riyadh, independent of the time zone of the system
    final ValidationResultList aResults = new VESLoader (s_aRepoStorage).loadVESAndApplyValidation (aVESID,
                                                                                                    ValidationSourceXML.create (null,
                                                                                                                                DOMReader.readXMLDOM ("<root />")),
                                                                                                    ValidationContext.createDefault (),
                                                                                                    aErrorList)
                                                                        .getValidationResultList ();
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());
    assertNotNull (aResults);
    assertTrue (aResults.getAllErrors ().toString (), aResults.containsNoError ());
  }

  @Test
  public void testSchTimeZoneInvalid ()
  {
    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch_timezone_invalid:1.0"),
                                                                              aErrorList);
    if (aLoaded != null)
      aLoaded.createVES ();
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("The time zone 'Mars/Olympus' is unknown"));
  }

  @NonNull
  private static ValidationResultList _validateMini (@NonNull final String sArtifactID)
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test:" + sArtifactID + ":1.0");
    final IValidationSourceXML aValidationSource = ValidationSourceXML.create (new ClassPathResource ("ves/test1/mini-valid.xml"));
    final ErrorList aErrorList = new ErrorList ();
    final ValidationResultList aValidationResultList = new VESLoader (s_aRepoStorage).loadVESAndApplyValidation (aVESID,
                                                                                                                 aValidationSource,
                                                                                                                 ValidationContext.createDefault (),
                                                                                                                 aErrorList)
                                                                                     .getValidationResultList ();
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());
    assertNotNull (aValidationResultList);
    return aValidationResultList;
  }

  @Test
  public void testXsdPreconditionFulfilled ()
  {
    final ValidationResultList aResults = _validateMini ("xsd-precondition-true");
    assertEquals (1, aResults.size ());
    assertFalse (aResults.get (0).getValidity ().isSkipped ());
    assertTrue (aResults.get (0).getErrorList ().toString (), aResults.get (0).getErrorList ().containsNoError ());
  }

  @Test
  public void testXsdPreconditionNotFulfilled ()
  {
    final ValidationResultList aResults = _validateMini ("xsd-precondition-false");
    assertEquals (1, aResults.size ());
    assertTrue (aResults.get (0).getValidity ().isNotApplicable ());
    // Nothing applied, so the overall result is unclear
    assertTrue (aResults.getOverallValidity ().isUnclear ());
  }

  @Test
  public void testXsdPreconditionInvalid ()
  {
    // The prefix "b" is not mapped
    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:xsd-precondition-invalid:1.0"),
                                                                              aErrorList);
    assertNull (aLoaded);
    assertTrue (aErrorList.toString (), aErrorList.containsAtLeastOneError ());
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("The precondition is invalid"));
  }

  @Test
  public void testLicenses ()
  {
    final ErrorList aErrorList = new ErrorList ();
    LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:xsd-precondition-true:1.0"),
                                                                        aErrorList);
    assertNotNull (aLoaded);
    assertTrue (aLoaded.getHeader ().hasLicense ());
    final ICommonsList <LoadedVES.License> aLicenses = aLoaded.getHeader ().getAllLicenses ();
    assertEquals (2, aLicenses.size ());
    assertEquals (new LoadedVES.License ("Apache License, Version 2.0", "Apache-2.0"), aLicenses.get (0));
    assertEquals (new LoadedVES.License ("Custom licence", null), aLicenses.get (1));

    // No licence
    aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:xsd-precondition-false:1.0"),
                                                              aErrorList);
    assertNotNull (aLoaded);
    assertFalse (aLoaded.getHeader ().hasLicense ());
    assertTrue (aLoaded.getHeader ().getAllLicenses ().isEmpty ());
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());
  }

  @Test
  public void testMetadata ()
  {
    final ErrorList aErrorList = new ErrorList ();
    LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:xsd-precondition-true:1.0"),
                                                                        aErrorList);
    assertNotNull (aLoaded);
    assertTrue (aLoaded.getHeader ().hasMetadata ());
    final ICommonsOrderedMap <String, String> aMetadata = aLoaded.getHeader ().getAllMetadata ();
    assertEquals (3, aMetadata.size ());
    assertEquals ("owner", aMetadata.getFirstKey ());
    assertEquals ("phive team", aMetadata.get ("owner"));
    // Value is trimmed
    assertEquals ("https://github.com/phax/phive", aMetadata.get ("source-url"));
    // Reserved keys are loaded as well
    assertEquals ("reserved key", aMetadata.get ("ves-internal"));

    // No metadata
    aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:xsd-precondition-false:1.0"),
                                                              aErrorList);
    assertNotNull (aLoaded);
    assertFalse (aLoaded.getHeader ().hasMetadata ());
    assertTrue (aLoaded.getHeader ().getAllMetadata ().isEmpty ());
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());
  }

  @Test
  public void testIsValidMetadataKey ()
  {
    assertFalse (VESMetadataHelper.isValidMetadataKey (null));
    assertFalse (VESMetadataHelper.isValidMetadataKey (""));
    assertTrue (VESMetadataHelper.isValidMetadataKey ("a"));
    assertTrue (VESMetadataHelper.isValidMetadataKey (StringHelper.getRepeated ('a',
                                                                                VESMetadataHelper.METADATA_KEY_MAX_LEN)));
    assertFalse (VESMetadataHelper.isValidMetadataKey (StringHelper.getRepeated ('a',
                                                                                 VESMetadataHelper.METADATA_KEY_MAX_LEN +
                                                                                      1)));
    assertTrue (VESMetadataHelper.isValidMetadataKey ("_.-0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"));
    assertTrue (VESMetadataHelper.isValidMetadataKey ("ves-internal"));
    assertFalse (VESMetadataHelper.isValidMetadataKey ("$"));
    assertFalse (VESMetadataHelper.isValidMetadataKey ("a b"));
    assertFalse (VESMetadataHelper.isValidMetadataKey (" a"));
    assertFalse (VESMetadataHelper.isValidMetadataKey ("\u00e4"));
  }

  @Test
  public void testIsValidMetadataValue ()
  {
    assertFalse (VESMetadataHelper.isValidMetadataValue (null));
    assertTrue (VESMetadataHelper.isValidMetadataValue (""));
    assertTrue (VESMetadataHelper.isValidMetadataValue ("$"));
    assertTrue (VESMetadataHelper.isValidMetadataValue ("abc def\tghi"));
    assertTrue (VESMetadataHelper.isValidMetadataValue (StringHelper.getRepeated ('a',
                                                                                  VESMetadataHelper.METADATA_VALUE_MAX_LEN)));
    assertFalse (VESMetadataHelper.isValidMetadataValue (StringHelper.getRepeated ('a',
                                                                                   VESMetadataHelper.METADATA_VALUE_MAX_LEN +
                                                                                        1)));
    assertFalse (VESMetadataHelper.isValidMetadataValue ("abc\ndef"));
    assertFalse (VESMetadataHelper.isValidMetadataValue ("abc\rdef"));
    assertFalse (VESMetadataHelper.isValidMetadataValue ("abc\0def"));
  }

  @Test
  public void testMetadataInvalid ()
  {
    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:metadata-invalid:1.0"),
                                                                              aErrorList);
    assertNull (aLoaded);
    final String sErrors = aErrorList.toString ();
    assertTrue (sErrors, sErrors.contains ("The 'metadata' key '' is invalid"));
    assertTrue (sErrors, sErrors.contains ("The 'metadata' key 'a b' is invalid"));
    assertTrue (sErrors, sErrors.contains ("The value of the 'metadata' key 'multi' is invalid"));
    assertTrue (sErrors, sErrors.contains ("The 'metadata' key 'owner' is contained more than once"));
  }

  @Test
  public void testStatusReplacementInvalid ()
  {
    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:status-replacement-invalid:1.0"),
                                                                              aErrorList);
    assertNull (aLoaded);
    final String sErrors = aErrorList.toString ();
    assertTrue (sErrors,
                sErrors.contains ("The replacement VESID 'com.helger.phive.test:test_sch:3.0:a b' is invalid"));
  }

  @Test
  public void testSchEngineUnsupported ()
  {
    // "xslt" is known to ph-schematron but not supported by the loader for resource type "sch"
    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:sch-engine-unsupported:1.0"),
                                                                              aErrorList);
    assertNull (aLoaded);
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("Schematron engine 'xslt' is not supported"));
  }

  @Test
  public void testSchOneLayerFailed ()
  {
    // The first Schematron is fine, the second one fails - the VES must not be loaded
    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:sch-one-layer-failed:1.0"),
                                                                              aErrorList);
    assertNull (aLoaded);
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("Schematron engine 'xslt' is not supported"));
  }

  private static void _testDiamond (final boolean bEager)
  {
    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage,
                                             VESLoaderConfig.builder ().useEagerRequirementLoading (bEager).build ())
                                                                                                                     .loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test7:a:1.0"),
                                                                                                                                       aErrorList);
    assertNotNull (aErrorList.toString (), aLoaded);
    assertTrue (aErrorList.toString (), aErrorList.containsNoError ());

    final IValidationSourceXML aValidationSource = ValidationSourceXML.create (new ClassPathResource ("ves/test1/mini-valid.xml"));
    final ValidationResultList aValidationResultList = new ValidationResultList (aValidationSource);
    aLoaded.applyValidation (aValidationSource, aValidationResultList, ValidationContext.createDefault (Locale.US));
    // c (from b), b, c (partial), a
    assertEquals (4, aValidationResultList.size ());
    assertTrue (aValidationResultList.toString (), aValidationResultList.containsNoError ());
  }

  @Test
  public void testDiamondEager ()
  {
    // c is required twice, but there is no circular dependency
    _testDiamond (true);
  }

  @Test
  public void testDiamondLazy ()
  {
    // c is required twice, but there is no circular dependency
    _testDiamond (false);
  }

  @Test
  public void testCustomErrorDescription ()
  {
    final ErrorList aErrorList = new ErrorList ();
    final VesType aVES = new VES1Marshaller ().setCollectErrors (aErrorList)
                                              .read (new ClassPathResource ("ves/test1/sch-partial-requires-custom.ves"));
    assertNotNull (aVES);

    // Lazy loading - the requirement itself is not loaded
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage,
                                             VESLoaderConfig.builder ().useEagerRequirementLoading (false).build ())
                                                                                                                    .convertToLoadedVES (ValidationExecutorSetStatus.createValidNow (),
                                                                                                                                         aVES,
                                                                                                                                         new VESLoaderStatus (),
                                                                                                                                         aErrorList);
    assertNotNull (aLoaded);
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());
    assertEquals (1, aLoaded.getAllPartialRequires ().size ());

    final CustomErrorDetails aDetails = aLoaded.getAllPartialRequires ()
                                               .getFirstOrNull ()
                                               .getRequiredVES ()
                                               .getOutput ()
                                               .getAllCustomErrorDetails ()
                                               .get ("ID-1");
    assertNotNull (aDetails);
    assertSame (EErrorLevel.WARN, aDetails.getErrorLevel ());
    assertEquals ("pre", aDetails.getErrorTextPrefix ());
    assertTrue (aDetails.hasDescription ());
    assertEquals ("Downgraded because of a known issue", aDetails.getDescription ());
  }

  @NonNull
  private static String _readPeppolSbdh ()
  {
    return new String (StreamHelper.getAllBytes (new ClassPathResource ("external/test4/sbdh-base-example.xml")),
                       StandardCharsets.UTF_8);
  }

  @NonNull
  private static ValidationResultList _validatePeppolSbdh (@NonNull final String sXML)
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("org.peppol.bis3.sbdh-envelope:invoice:2026.5");
    final IValidationSourceXML aValidationSource = ValidationSourceXML.create (null, DOMReader.readXMLDOM (sXML));
    assertNotNull (aValidationSource.getNode ());

    final ErrorList aErrorList = new ErrorList ();
    final ValidationResultList ret = new VESLoader (s_aRepoStorage).loadVESAndApplyValidation (aVESID,
                                                                                               aValidationSource,
                                                                                               ValidationContext.createDefault (),
                                                                                               aErrorList)
                                                                   .getValidationResultList ();
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());
    assertNotNull (ret);
    return ret;
  }

  @Test
  public void test4PeppolSbdhStructure ()
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("org.peppol.bis3.sbdh-envelope:invoice:2026.5");
    for (final boolean bEager : new boolean [] { false, true })
    {
      final ErrorList aErrorList = new ErrorList ();
      final LoadedVES aLoaded = new VESLoader (s_aRepoStorage,
                                               VESLoaderConfig.builder ().useEagerRequirementLoading (bEager).build ())
                                                                                                                       .loadVESFromRepo (aVESID,
                                                                                                                                         aErrorList);
      assertNotNull (aLoaded);
      assertEquals (aErrorList.toString (), 0, aErrorList.size ());
      assertEquals (1, aLoaded.getAllPartialRequires ().size ());

      // SBDH XSD, partial (UBL XSD, CEN, Peppol), envelope rules
      final ICommonsList <IValidationExecutor <IValidationSource>> aExecutors = aLoaded.createVES ().getAllExecutors ();
      assertEquals (5, aExecutors.size ());
      assertEquals (ValidationExecutorXSD.class, aExecutors.get (0).getClass ());
      for (int i = 1; i <= 3; ++i)
        assertEquals (ValidationExecutorPartial.class, aExecutors.get (i).getClass ());
      assertEquals (ValidationExecutorXSD.class,
                    ((ValidationExecutorPartial) (IValidationExecutor <?>) aExecutors.get (1)).getWrappedExecutor ()
                                                                                              .getClass ());
      assertEquals (ValidationExecutorSchematron.class, aExecutors.get (4).getClass ());
    }
  }

  @Test
  public void test4PeppolSbdhValid ()
  {
    final ValidationResultList aResults = _validatePeppolSbdh (_readPeppolSbdh ());
    assertEquals (5, aResults.size ());
    assertTrue (aResults.getAllErrors ().toString (), aResults.containsNoError ());
    // All layers were executed
    for (int i = 0; i < aResults.size (); ++i)
      assertFalse (aResults.get (i).getValidity ().isSkipped ());
  }

  @Test
  public void test4PeppolSbdhReceiverMismatch ()
  {
    // Envelope rules
    final String sXML = _readPeppolSbdh ().replace (">0002:FR23342</Identifier>", ">0002:FR99999</Identifier>");
    final ErrorList aErrors = _validatePeppolSbdh (sXML).getAllErrors ();
    assertEquals (aErrors.toString (), 1, aErrors.size ());
    assertTrue (aErrors.toString (), aErrors.getFirstOrNull ().getErrorText (Locale.ROOT).contains ("[BR-SBDH-1]"));
  }

  @Test
  public void test4PeppolSbdhInvalidPayload ()
  {
    // Peppol BIS rules on the payload
    final String sXML = RegExHelper.stringReplacePattern ("<cbc:BuyerReference>[^<]*</cbc:BuyerReference>",
                                                          _readPeppolSbdh (),
                                                          "");
    final ErrorList aErrors = _validatePeppolSbdh (sXML).getAllErrors ();
    assertEquals (aErrors.toString (), 1, aErrors.size ());
    assertEquals (aErrors.toString (), "PEPPOL-EN16931-R003", aErrors.getFirstOrNull ().getErrorID ());
  }

  @Test
  public void test4PeppolSbdhPreconditionNotMet ()
  {
    // Not BIS Billing - the envelope rules are not applied
    final String sXML = _readPeppolSbdh ().replace ("poacc:billing:3.0</cbc:CustomizationID>",
                                                    "poacc:other:3.0</cbc:CustomizationID>");
    final ValidationResultList aResults = _validatePeppolSbdh (sXML);
    assertEquals (5, aResults.size ());
    assertFalse (aResults.get (3).getValidity ().isSkipped ());
    assertTrue (aResults.get (4).getValidity ().isSkipped ());
  }

  @Test
  public void test4PeppolSbdhInvalidPayloadXSD ()
  {
    // UBL XML Schema on the payload - stops the validation
    final String sXML = _readPeppolSbdh ().replace ("<cbc:BuyerReference>", "<cbc:Unknown/><cbc:BuyerReference>");
    final ValidationResultList aResults = _validatePeppolSbdh (sXML);
    assertTrue (aResults.get (0).getErrorList ().containsNoError ());
    assertTrue (aResults.get (1).getErrorList ().containsAtLeastOneError ());
    // Everything afterwards is skipped
    for (int i = 2; i < aResults.size (); ++i)
      assertTrue (aResults.get (i).getValidity ().isSkipped ());
  }

  @Test
  public void test4PeppolSbdhMissingEnvelope ()
  {
    // The business document without the envelope
    final String sSBDH = _readPeppolSbdh ();
    final String sXML = sSBDH.substring (sSBDH.indexOf ("<Invoice "),
                                         sSBDH.indexOf ("</Invoice>") + "</Invoice>".length ());
    final ValidationResultList aResults = _validatePeppolSbdh (sXML);
    // SBDH XML Schema fails and stops the validation
    assertTrue (aResults.get (0).getErrorList ().containsAtLeastOneError ());
    for (int i = 1; i < aResults.size (); ++i)
      assertTrue (aResults.get (i).getValidity ().isSkipped ());
  }

  @Test
  public void test2LoadXSD1 ()
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test2:test_xsd:1");
    final IValidationSourceXML aValidationSource = ValidationSourceXML.create (new ClassPathResource ("ves/test2/base-example.xml"));
    assertNotNull (aValidationSource.getNode ());

    final ErrorList aErrorList = new ErrorList ();
    final ValidationResultList aValidationResultList = new VESLoader (s_aRepoStorage).loadVESAndApplyValidation (aVESID,
                                                                                                                 aValidationSource,
                                                                                                                 ValidationContext.createDefault (),
                                                                                                                 aErrorList)
                                                                                     .getValidationResultList ();
    assertEquals (aErrorList.toString (), 0, aErrorList.size ());

    assertNotNull (aValidationResultList);
    assertEquals (1, aValidationResultList.size ());
    assertTrue (aValidationResultList.get (0).getErrorList ().toString (),
                aValidationResultList.get (0).getErrorList ().containsNoError ());
  }

  @Test
  public void test3RecursiveXSDEager ()
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test3:xsd1:1.0");

    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoadedVES = new VESLoader (s_aRepoStorage,
                                                VESLoaderConfig.builder ().useEagerRequirementLoading (true).build ())
                                                                                                                      .loadVESFromRepo (aVESID,
                                                                                                                                        aErrorList);
    // Loading of required fails immediately
    assertNull (aLoadedVES);

    aErrorList.getAllErrors ().forEach (x -> LOGGER.error (x.getAsString (Locale.US)));
  }

  @Test (expected = VESLoadingException.class)
  public void test3RecursiveXSDLazy ()
  {
    final DVRCoordinate aVESID = DVRCoordinate.parseOrNull ("com.helger.phive.test3:xsd1:1.0");

    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoadedVES = new VESLoader (s_aRepoStorage,
                                                VESLoaderConfig.builder ().useEagerRequirementLoading (false).build ())
                                                                                                                       .loadVESFromRepo (aVESID,
                                                                                                                                         aErrorList);
    // Requirements are not yet loaded - so Loading so OK so far
    assertNotNull (aLoadedVES);

    final IValidationSourceXML aValidationSource = ValidationSourceXML.create (new ClassPathResource ("ves/test1/mini-valid.xml"));
    assertNotNull (aValidationSource.getNode ());

    final ValidationResultList aValidationResultList = new ValidationResultList (aValidationSource);
    // Should throw a VESLoadingException
    aLoadedVES.applyValidation (aValidationSource, aValidationResultList, ValidationContext.createDefault (Locale.US));
  }

  @Test
  public void testInvalidCoordinatesAreLoadingErrors ()
  {
    // Previously an IllegalStateException
    final String sVES = "<ves xmlns='urn:com:helger:phive:ves:v1.0'>" +
                        "<groupId>com.helger.phive.test</groupId><artifactId>invalid</artifactId><version>1 0</version>" +
                        "<name>Invalid version</name>" +
                        "<xsd><resource><groupId>com.helger.phive.test</groupId><artifactId>mini</artifactId><version>1.0</version><type>xsd</type></resource></xsd>" +
                        "</ves>";
    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESDirect (new ReadableResourceString ("invalid.ves",
                                                                                                        sVES,
                                                                                                        StandardCharsets.UTF_8),
                                                                            aErrorList);
    assertNull (aLoaded);
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("The coordinates of the VES"));
  }

  @Test
  public void testDuplicateNamespacePrefixIsLoadingError ()
  {
    final String sVES = "<ves xmlns='urn:com:helger:phive:ves:v1.0'>" +
                        "<groupId>com.helger.phive.test</groupId><artifactId>dup-ns</artifactId><version>1.0</version>" +
                        "<name>Duplicate namespace prefix</name>" +
                        "<schematron><resource><groupId>com.helger.phive.test</groupId><artifactId>mini-sch1</artifactId><version>2023.8</version><type>sch</type></resource>" +
                        "<engine>iso-schematron</engine>" +
                        "<namespaces><namespace prefix='a' uri='urn:a' /><namespace prefix='a' uri='urn:b' /></namespaces>" +
                        "</schematron>" +
                        "</ves>";
    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESDirect (new ReadableResourceString ("dup-ns.ves",
                                                                                                        sVES,
                                                                                                        StandardCharsets.UTF_8),
                                                                            aErrorList);
    assertNull (aLoaded);
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("The namespace prefix 'a' is already mapped"));
  }

  @Test
  public void testConfigAndCachedVES ()
  {
    // Requirements are loaded eagerly by default
    assertTrue (VESLoaderConfig.createDefault ().isUseEagerRequirementLoading ());
    assertTrue (new VESLoader (s_aRepoStorage).getConfig ().isUseEagerRequirementLoading ());

    final ErrorList aErrorList = new ErrorList ();
    final LoadedVES aLoaded = new VESLoader (s_aRepoStorage).loadVESFromRepo (DVRCoordinate.parseOrNull ("com.helger.phive.test:test_sch:2.0"),
                                                                              aErrorList);
    assertNotNull (aErrorList.toString (), aLoaded);
    // The executor set is created only once
    assertSame (aLoaded.createVES (), aLoaded.createVES ());
  }
}
