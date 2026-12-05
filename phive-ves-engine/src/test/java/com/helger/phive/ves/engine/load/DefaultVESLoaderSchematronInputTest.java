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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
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
import com.helger.phive.ves.v10.VesInputType;
import com.helger.phive.ves.v10.VesOptionType;
import com.helger.phive.ves.v10.VesResourceType;
import com.helger.phive.ves.v10.VesSchematronType;
import com.helger.phive.xml.schematron.ValidationExecutorSchematron;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Test class for class {@link DefaultVESLoaderSchematron} with input options.
 *
 * @author Philip Helger
 */
public final class DefaultVESLoaderSchematronInputTest
{
  private static final String GROUP_ID = "com.helger.phive.test";
  // Phase "failing" activates a pattern with an assertion that always fails, phase "passing" one
  // that always passes. Without a phase, all patterns are active.
  private static final String SCH = "<schema xmlns='http://purl.oclc.org/dsdl/schematron' queryBinding='xslt2'>" +
                                    "<phase id='failing'><active pattern='pf' /></phase>" +
                                    "<phase id='passing'><active pattern='pp' /></phase>" +
                                    "<pattern id='pf'><rule context='/root'><assert id='F' test='false()'>fails</assert></rule></pattern>" +
                                    "<pattern id='pp'><rule context='/root'><assert id='P' test='true()'>passes</assert></rule></pattern>" +
                                    "</schema>";
  private static final String XSLT = "<xsl:stylesheet version='2.0' xmlns:xsl='http://www.w3.org/1999/XSL/Transform' xmlns:svrl='http://purl.oclc.org/dsdl/svrl'>" +
                                     "<xsl:param name='p' select=\"'ok'\" />" +
                                     "<xsl:template match='/'>" +
                                     "<svrl:schematron-output>" +
                                     "<svrl:active-pattern />" +
                                     "<svrl:fired-rule context='/root' />" +
                                     "<xsl:if test=\"$p = 'fail'\">" +
                                     "<svrl:failed-assert test='false()' location='/root'><svrl:text>Parameter is fail</svrl:text></svrl:failed-assert>" +
                                     "</xsl:if>" +
                                     "</svrl:schematron-output>" +
                                     "</xsl:template>" +
                                     "</xsl:stylesheet>";

  @NonNull
  private static VesOptionType _option (@NonNull final String sName, @NonNull final String sValue)
  {
    final VesOptionType ret = new VesOptionType ();
    ret.setName (sName);
    ret.setValue (sValue);
    return ret;
  }

  @Nullable
  private static IValidationExecutor <IValidationSourceXML> _load (@NonNull final String sType,
                                                                   @Nullable final String sEngine,
                                                                   @Nullable final String sXsltProcessor,
                                                                   @Nullable final String sTimeZone,
                                                                   @NonNull final ErrorList aErrorList,
                                                                   @NonNull final VesOptionType... aOptions)
  {
    final RepoStorageInMemory aRepo = RepoStorageInMemory.createDefault ("test",
                                                                         ERepoWritable.WITH_WRITE,
                                                                         ERepoDeletable.WITHOUT_DELETE);
    final String sContent;
    if (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH.equals (sType))
    {
      // SchXslt for XSLT 1 only accepts the query binding "xslt"
      sContent = "schxslt-xslt1".equals (sEngine) ? SCH.replace ("'xslt2'", "'xslt'") : SCH;
    }
    else
      sContent = XSLT;
    assertTrue (aRepo.write (RepoStorageKeyOfArtefact.of (DVRCoordinate.parseOrNull (GROUP_ID + ":rules:1.0"),
                                                          "." + sType),
                             RepoStorageContentByteArray.of (sContent.getBytes (StandardCharsets.UTF_8))).isSuccess ());

    final VesResourceType aResource = new VesResourceType ();
    aResource.setGroupId (GROUP_ID);
    aResource.setArtifactId ("rules");
    aResource.setVersion ("1.0");
    aResource.setType (sType);

    final VesInputType aInput = new VesInputType ();
    for (final VesOptionType aOption : aOptions)
      aInput.addOption (aOption);

    final VesSchematronType aSCH = new VesSchematronType ();
    aSCH.setResource (aResource);
    aSCH.setEngine (sEngine);
    aSCH.setXsltProcessor (sXsltProcessor);
    aSCH.setTimeZone (sTimeZone);
    aSCH.setInput (aInput);

    final ICommonsList <IValidationExecutor <IValidationSourceXML>> ret = new DefaultVESLoaderSchematron ().loadSchematrons (aRepo,
                                                                                                                             new CommonsArrayList <> (aSCH),
                                                                                                                             null,
                                                                                                                             aErrorList,
                                                                                                                             (aCoord,
                                                                                                                              sFileExt) -> aRepo.read (RepoStorageKeyOfArtefact.of (aCoord,
                                                                                                                                                                                    sFileExt)));
    return ret.isEmpty () ? null : ret.getFirstOrNull ();
  }

  @Nullable
  private static IValidationExecutor <IValidationSourceXML> _load (@NonNull final String sType,
                                                                   @Nullable final String sEngine,
                                                                   @NonNull final ErrorList aErrorList,
                                                                   @NonNull final VesOptionType... aOptions)
  {
    return _load (sType, sEngine, null, null, aErrorList, aOptions);
  }

  @NonNull
  private static ValidationResult _validate (@NonNull final IValidationExecutor <IValidationSourceXML> aExecutor)
  {
    final IValidationSourceXML aSource = ValidationSourceXML.create ("test", DOMReader.readXMLDOM ("<root />"));
    return aExecutor.applyValidation (aSource, ValidationContext.createDefault (Locale.ROOT));
  }

  private static void _assertLoadError (@NonNull final String sType,
                                        @Nullable final String sEngine,
                                        @NonNull final String sExpectedText,
                                        @NonNull final VesOptionType... aOptions)
  {
    final ErrorList aErrorList = new ErrorList ();
    assertNull (_load (sType, sEngine, aErrorList, aOptions));
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains (sExpectedText));
  }

  @Test
  public void testPhase ()
  {
    for (final String sEngine : new String [] { "pure-xpath",
                                                "pure-xslt",
                                                "iso-schematron",
                                                "schxslt-xslt1",
                                                "schxslt",
                                                "schxslt2" })
    {
      ErrorList aErrorList = new ErrorList ();
      IValidationExecutor <IValidationSourceXML> aExecutor = _load (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                                                                    sEngine,
                                                                    aErrorList,
                                                                    _option ("phase", "passing"));
      assertTrue (sEngine + ": " + aErrorList, aErrorList.isEmpty ());
      assertEquals ("passing", ((ValidationExecutorSchematron) aExecutor).getPhase ());
      assertTrue (sEngine, _validate (aExecutor).getErrorList ().containsNoError ());

      aErrorList = new ErrorList ();
      aExecutor = _load (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                         sEngine,
                         aErrorList,
                         _option ("phase", "failing"));
      assertTrue (sEngine + ": " + aErrorList, aErrorList.isEmpty ());
      assertTrue (sEngine, _validate (aExecutor).getErrorList ().containsAtLeastOneError ());
    }
  }

  @Test
  public void testParameter ()
  {
    final ErrorList aErrorList = new ErrorList ();
    final IValidationExecutor <IValidationSourceXML> aExecutor = _load (DefaultVESLoaderSchematron.RESOURCE_TYPE_XSLT,
                                                                        null,
                                                                        aErrorList,
                                                                        _option ("p", "fail"));
    assertTrue (aErrorList.toString (), aErrorList.isEmpty ());
    assertEquals ("fail", ((ValidationExecutorSchematron) aExecutor).getAllParameters ().get ("p"));
    assertTrue (_validate (aExecutor).getErrorList ().containsAtLeastOneError ());
  }

  @Test
  public void testParameterSCH ()
  {
    final ErrorList aErrorList = new ErrorList ();
    final IValidationExecutor <IValidationSourceXML> aExecutor = _load (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                                                                        "schxslt2",
                                                                        aErrorList,
                                                                        _option ("phase", "passing"),
                                                                        _option ("p", "v"));
    assertTrue (aErrorList.toString (), aErrorList.isEmpty ());
    final ValidationExecutorSchematron aSCH = (ValidationExecutorSchematron) aExecutor;
    assertEquals ("passing", aSCH.getPhase ());
    assertEquals ("v", aSCH.getAllParameters ().get ("p"));
    // The phase must not end up as a parameter
    assertEquals (1, aSCH.getAllParameters ().size ());
  }

  @Test
  public void testErrors ()
  {
    // Only "phase" for the pure engine
    _assertLoadError (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                      "pure-xpath",
                      "The Schematron input option 'p' is not supported for Schematron engine 'pure-xpath'",
                      _option ("p", "v"));
    _assertLoadError (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                      "pure-xslt",
                      "The Schematron input option 'p' is not supported for Schematron engine 'pure-xslt'",
                      _option ("p", "v"));

    // No phase for prebuilt XSLTs
    _assertLoadError (DefaultVESLoaderSchematron.RESOURCE_TYPE_XSLT,
                      null,
                      "The Schematron input option 'phase' is not supported for Schematron resource type 'xslt'",
                      _option ("phase", "x"));

    // Reserved
    _assertLoadError (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                      "iso-schematron",
                      "The Schematron input option 'langCode' is reserved",
                      _option ("langCode", "de"));

    // Duplicate
    _assertLoadError (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                      "iso-schematron",
                      "The Schematron input option 'p' is contained more than once",
                      _option ("p", "a"),
                      _option ("p", "b"));
  }

  @Test
  public void testEngineAliasNotSupported ()
  {
    _assertLoadError (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                      "iso",
                      "Schematron engine 'iso' is an alias, which is not supported. Use the ID 'iso-schematron' instead.");
    _assertLoadError (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH, "sch", "Use the ID 'iso-schematron' instead.");
    _assertLoadError (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH, "pure", "Use the ID 'pure-xpath' instead.");
    _assertLoadError (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH, "schxslt1", "Use the ID 'schxslt' instead.");

    // Case sensitive
    _assertLoadError (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH, "ISO-Schematron", "is unknown");
  }

  @Test
  public void testXsltProcessor ()
  {
    // Saxon and phoxtrot for all XSLT based engines and prebuilt XSLTs
    for (final String sXsltProcessor : new String [] { DefaultVESLoaderSchematron.XSLT_PROCESSOR_SAXON,
                                                       DefaultVESLoaderSchematron.XSLT_PROCESSOR_PHOXTROT })
    {
      for (final String sEngine : new String [] { "pure-xslt",
                                                  "iso-schematron",
                                                  "schxslt-xslt1",
                                                  "schxslt",
                                                  "schxslt2" })
      {
        final ErrorList aErrorList = new ErrorList ();
        final IValidationExecutor <IValidationSourceXML> aExecutor = _load (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                                                                            sEngine,
                                                                            sXsltProcessor,
                                                                            null,
                                                                            aErrorList,
                                                                            _option ("phase", "failing"));
        assertNotNull (aExecutor);
        assertTrue (sEngine + ": " + aErrorList, aErrorList.isEmpty ());
        assertEquals (sXsltProcessor, ((ValidationExecutorSchematron) aExecutor).getXsltProcessor ().getID ());
        assertTrue (sEngine + " on " + sXsltProcessor,
                    _validate (aExecutor).getErrorList ().containsAtLeastOneError ());
      }

      final ErrorList aErrorList = new ErrorList ();
      final IValidationExecutor <IValidationSourceXML> aExecutor = _load (DefaultVESLoaderSchematron.RESOURCE_TYPE_XSLT,
                                                                          null,
                                                                          sXsltProcessor,
                                                                          null,
                                                                          aErrorList,
                                                                          _option ("p", "fail"));
      assertNotNull (aExecutor);
      assertTrue (aErrorList.toString (), aErrorList.isEmpty ());
      assertEquals (sXsltProcessor, ((ValidationExecutorSchematron) aExecutor).getXsltProcessor ().getID ());
      assertTrue (sXsltProcessor, _validate (aExecutor).getErrorList ().containsAtLeastOneError ());
    }

    // Absent - the default is used
    ErrorList aErrorList = new ErrorList ();
    final IValidationExecutor <IValidationSourceXML> aExecutor = _load (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                                                                        "schxslt2",
                                                                        null,
                                                                        null,
                                                                        aErrorList);
    assertNotNull (aExecutor);
    assertTrue (aErrorList.toString (), aErrorList.isEmpty ());
    assertNull (((ValidationExecutorSchematron) aExecutor).getXsltProcessor ());
    assertEquals (DefaultVESLoaderSchematron.XSLT_PROCESSOR_SAXON, DefaultVESLoaderSchematron.DEFAULT_XSLT_PROCESSOR);

    // Unknown
    aErrorList = new ErrorList ();
    assertNull (_load (DefaultVESLoaderSchematron.RESOURCE_TYPE_XSLT, null, "xalan", null, aErrorList));
    assertTrue (aErrorList.toString (),
                aErrorList.toString ().contains ("The XSLT processor 'xalan' is unknown. Supported IDs are: "));
    assertTrue (aErrorList.toString (), aErrorList.toString ().contains ("'phoxtrot'"));

    // No XSLT processor for the pure engine
    aErrorList = new ErrorList ();
    assertNull (_load (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                       "pure-xpath",
                       DefaultVESLoaderSchematron.XSLT_PROCESSOR_SAXON,
                       null,
                       aErrorList));
    assertTrue (aErrorList.toString (),
                aErrorList.toString ()
                          .contains ("The XSLT processor 'saxon' cannot be used for Schematron engine 'pure-xpath'"));
  }

  @Test
  public void testTimeZone ()
  {
    // All XSLT based engines and prebuilt XSLTs
    for (final String sEngine : new String [] { "pure-xslt", "iso-schematron", "schxslt-xslt1", "schxslt", "schxslt2" })
    {
      final ErrorList aErrorList = new ErrorList ();
      final IValidationExecutor <IValidationSourceXML> aExecutor = _load (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH,
                                                                          sEngine,
                                                                          null,
                                                                          "Asia/Riyadh",
                                                                          aErrorList);
      assertNotNull (aExecutor);
      assertTrue (sEngine + ": " + aErrorList, aErrorList.isEmpty ());
      assertEquals (ZoneId.of ("Asia/Riyadh"), ((ValidationExecutorSchematron) aExecutor).getTimeZone ());
    }

    ErrorList aErrorList = new ErrorList ();
    IValidationExecutor <IValidationSourceXML> aExecutor = _load (DefaultVESLoaderSchematron.RESOURCE_TYPE_XSLT,
                                                                  null,
                                                                  null,
                                                                  "+03:00",
                                                                  aErrorList);
    assertNotNull (aExecutor);
    assertTrue (aErrorList.toString (), aErrorList.isEmpty ());
    assertEquals (ZoneOffset.ofHours (3), ((ValidationExecutorSchematron) aExecutor).getTimeZone ());

    // Absent - the system default is used
    aErrorList = new ErrorList ();
    aExecutor = _load (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH, "schxslt2", null, null, aErrorList);
    assertNotNull (aExecutor);
    assertTrue (aErrorList.toString (), aErrorList.isEmpty ());
    assertNull (((ValidationExecutorSchematron) aExecutor).getTimeZone ());

    // Unknown
    for (final String sTimeZone : new String [] { "", "Mars/Olympus", "asia/riyadh", "+25:00" })
    {
      aErrorList = new ErrorList ();
      assertNull (_load (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH, "schxslt2", null, sTimeZone, aErrorList));
      assertTrue (aErrorList.toString (),
                  aErrorList.toString ().contains ("The time zone '" + sTimeZone + "' is unknown"));
    }

    // No time zone for the pure engine
    aErrorList = new ErrorList ();
    assertNull (_load (DefaultVESLoaderSchematron.RESOURCE_TYPE_SCH, "pure-xpath", null, "Asia/Riyadh", aErrorList));
    assertTrue (aErrorList.toString (),
                aErrorList.toString ()
                          .contains ("The time zone 'Asia/Riyadh' cannot be used for Schematron engine 'pure-xpath'"));
  }
}
