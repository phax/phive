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
package com.helger.phive.api.result.report;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.time.Duration;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.base.location.SimpleLocation;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diagnostics.error.text.ConstantHasErrorText;
import com.helger.io.resource.inmemory.ReadableResourceString;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.artefact.ValidationArtefact;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.result.label.EPhiveResultLabel;
import com.helger.phive.api.validity.EExtendedValidity;
import com.helger.schematron.svrl.SVRLResourceError;

/**
 * Test class for class {@link PhiveReportModel}.
 *
 * @author Philip Helger
 */
public final class PhiveReportModelTest
{
  private static final class MockSettings extends AbstractPhiveReportSettings <MockSettings>
  {
    MockSettings ()
    {
      this (Locale.US);
    }

    MockSettings (@NonNull final Locale aDisplayLocale)
    {
      super (aDisplayLocale);
    }
  }

  @NonNull
  private static ValidationArtefact _createVA ()
  {
    return new ValidationArtefact (EValidationType.SCHEMATRON_SCH_ISO_XSLT2,
                                   ReadableResourceString.utf8 ("x.sch", "x"));
  }

  @Test
  public void testBasic ()
  {
    final ErrorList aErrors = new ErrorList ();
    aErrors.add (SingleError.builderError ().errorID ("E1").errorText ("Error 1").build ());
    aErrors.add (SingleError.builderWarn ()
                            .errorID ("W1")
                            .errorLocation (new SimpleLocation ("doc.xml", 3, 4))
                            .errorText ("Warning 1")
                            .build ());
    aErrors.add (new SVRLResourceError (null,
                                        EErrorLevel.INFO,
                                        "I1",
                                        null,
                                        null,
                                        new ConstantHasErrorText ("Info 1"),
                                        null,
                                        "count(x) = 1"));

    final ValidationResultList aVRL = ValidationResultList.createNoSource ();
    aVRL.add (new ValidationResult (_createVA (), aErrors, EExtendedValidity.INVALID, Duration.ofMillis (5)));
    aVRL.add (ValidationResult.createSkippedResult (_createVA ()));

    final PhiveReportModel aModel = new MockSettings ().vendor ("", null).createReportModel (aVRL);
    // Empty vendor is ignored
    assertNull (aModel.vendorName ());
    assertTrue (aModel.showFooter ());

    final PhiveReportSummary aSummary = aModel.summary ();
    assertSame (EExtendedValidity.INVALID, aSummary.validity ());
    assertEquals ("Error", aSummary.validityText ());
    assertTrue (aSummary.interrupted ());
    assertEquals (1, aSummary.errorCount ());
    assertEquals (1, aSummary.warningCount ());
    assertNull (aSummary.durationText ());

    assertEquals (2, aModel.layers ().size ());
    final PhiveReportLayer aLayer1 = aModel.layers ().get (0);
    assertEquals (1, aLayer1.index ());
    assertTrue (aLayer1.isExecuted ());
    assertTrue (aLayer1.showLocationColumn ());
    // The default test extractor takes the test of Schematron errors
    assertTrue (aLayer1.showTestColumn ());
    assertEquals ("5 ms", aLayer1.durationText ());
    assertEquals (3, aLayer1.rows ().size ());
    assertSame (EPhiveReportSeverity.ERROR, aLayer1.rows ().get (0).severity ());
    assertSame (EPhiveReportSeverity.WARNING, aLayer1.rows ().get (1).severity ());
    assertEquals ("doc.xml:3:4", aLayer1.rows ().get (1).locationText ());
    assertSame (EPhiveReportSeverity.SUCCESS, aLayer1.rows ().get (2).severity ());
    assertEquals ("count(x) = 1", aLayer1.rows ().get (2).test ());

    final PhiveReportLayer aLayer2 = aModel.layers ().get (1);
    assertFalse (aLayer2.isExecuted ());
    assertEquals ("Skipped", aLayer2.validityText ());
    assertTrue (aLayer2.rows ().isEmpty ());

    // Without test extractor and with a custom label
    final PhiveReportModel aModel2 = new MockSettings ().errorTestExtractor (null)
                                                        .label (EPhiveResultLabel.SEVERITY_ERROR, "Fehler!")
                                                        .createReportModel (aVRL);
    assertFalse (aModel2.layers ().get (0).showTestColumn ());
    assertEquals ("Fehler!", aModel2.summary ().validityText ());
  }

  @Test
  public void testDurationText ()
  {
    final MockSettings aEN = new MockSettings ();
    final MockSettings aDE = new MockSettings (Locale.GERMANY);
    assertEquals ("0 \u00B5s", PhiveReportModel._getDurationText (aEN, Duration.ZERO));
    assertEquals ("0 \u00B5s", PhiveReportModel._getDurationText (aEN, Duration.ofMillis (-5)));
    assertEquals ("850 \u00B5s", PhiveReportModel._getDurationText (aEN, Duration.ofNanos (850_123)));
    assertEquals ("1 ms", PhiveReportModel._getDurationText (aEN, Duration.ofMillis (1)));
    assertEquals ("999 ms", PhiveReportModel._getDurationText (aEN, Duration.ofMillis (999)));
    assertEquals ("1 s", PhiveReportModel._getDurationText (aEN, Duration.ofSeconds (1)));
    assertEquals ("12.35 s", PhiveReportModel._getDurationText (aEN, Duration.ofMillis (12_345)));
    assertEquals ("12,35 s", PhiveReportModel._getDurationText (aDE, Duration.ofMillis (12_345)));
    assertEquals ("1 min", PhiveReportModel._getDurationText (aEN, Duration.ofMinutes (1)));
    assertEquals ("2 min 5 s", PhiveReportModel._getDurationText (aEN, Duration.ofSeconds (125)));
    assertEquals ("1 h 0 min 7 s", PhiveReportModel._getDurationText (aEN, Duration.ofSeconds (3607)));
    assertEquals ("1 h 1 min", PhiveReportModel._getDurationText (aEN, Duration.ofSeconds (3660)));
  }

  @Test
  public void testLocationText ()
  {
    assertNull (PhiveReportModel.getLocationText (SingleError.builderError ().build ()));
    assertEquals ("a",
                  PhiveReportModel.getLocationText (SingleError.builderError ()
                                                               .errorLocation (new SimpleLocation ("a"))
                                                               .build ()));
    assertEquals ("a:1",
                  PhiveReportModel.getLocationText (SingleError.builderError ()
                                                               .errorLocation (new SimpleLocation ("a", 1, -1))
                                                               .build ()));
    assertEquals ("1:2",
                  PhiveReportModel.getLocationText (SingleError.builderError ()
                                                               .errorLocation (new SimpleLocation (null, 1, 2))
                                                               .build ()));
  }
}
