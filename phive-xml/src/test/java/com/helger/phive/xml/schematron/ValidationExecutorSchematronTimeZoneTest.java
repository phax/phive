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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.Test;

import com.helger.diagnostics.error.list.IErrorList;
import com.helger.io.resource.IReadableResource;
import com.helger.io.resource.inmemory.ReadableResourceString;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.execute.ValidationContext;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.schematron.api.xslt.processor.ISchematronXsltProcessor;
import com.helger.schematron.phoxtrot.PhoxtrotXsltProcessor;
import com.helger.schematron.saxon.SaxonXsltProcessor;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Test class for the time zone of the current date and time in class
 * {@link ValidationExecutorSchematron}.
 *
 * @author Philip Helger
 */
public final class ValidationExecutorSchematronTimeZoneTest
{
  private static final EValidationType [] XSLT2_TYPES = { EValidationType.SCHEMATRON_PURE_XSLT2,
                                                          EValidationType.SCHEMATRON_PURE_XSLT3,
                                                          EValidationType.SCHEMATRON_SCH_ISO_XSLT2,
                                                          EValidationType.SCHEMATRON_SCHXSLT1_XSLT2,
                                                          EValidationType.SCHEMATRON_SCHXSLT2_XSLT3 };
  /** No daylight saving time, so the offsets are always the same */
  private static final ZoneId ZONE_RIYADH = ZoneId.of ("Asia/Riyadh");
  private static final ZoneId ZONE_HONOLULU = ZoneId.of ("Pacific/Honolulu");

  @NonNull
  private static IReadableResource _createSchematron ()
  {
    // The asserts fail, if the implicit time zone or the time zone of current-date() is not the
    // one of Riyadh
    return new ReadableResourceString ("tz.sch",
                                       "<schema xmlns='http://purl.oclc.org/dsdl/schematron' queryBinding='xslt2'>" +
                                                 "<ns prefix='xs' uri='http://www.w3.org/2001/XMLSchema'/>" +
                                                 "<pattern id='p'><rule context='/root'>" +
                                                 "<assert id='TZ-01' test=\"implicit-timezone() eq xs:dayTimeDuration('PT3H')\">Implicit time zone is not +03:00</assert>" +
                                                 "<assert id='TZ-02' test=\"ends-with(string(current-date()), '+03:00')\">Current date is not in +03:00</assert>" +
                                                 "</rule></pattern>" +
                                                 "</schema>",
                                       StandardCharsets.UTF_8);
  }

  @NonNull
  private static ValidationExecutorSchematron _create (@NonNull final EValidationType eType,
                                                       @Nullable final ISchematronXsltProcessor aXsltProcessor,
                                                       @Nullable final ZoneId aTimeZone)
  {
    return new ValidationExecutorSchematronBuilder ().validationType (eType)
                                                      .resource (_createSchematron ())
                                                      .cacheSchematron (false)
                                                      .xsltProcessor (aXsltProcessor)
                                                      .timeZone (aTimeZone)
                                                      .build ();
  }

  @NonNull
  private static IErrorList _validate (@NonNull final ValidationExecutorSchematron aExecutor)
  {
    final ValidationResult aResult = aExecutor.applyValidation (ValidationSourceXML.create ("test",
                                                                                            DOMReader.readXMLDOM ("<root />")),
                                                                ValidationContext.createDefault (Locale.ROOT));
    return aResult.getErrorList ();
  }

  @Test
  public void testAllXsltTypesAndProcessors ()
  {
    for (final EValidationType eType : XSLT2_TYPES)
      for (final ISchematronXsltProcessor aXsltProcessor : new ISchematronXsltProcessor [] { new SaxonXsltProcessor (),
                                                                                            new PhoxtrotXsltProcessor () })
      {
        final String sCtx = eType + " on " + aXsltProcessor.getID ();

        // Riyadh matches the rules
        IErrorList aErrors = _validate (_create (eType, aXsltProcessor, ZONE_RIYADH));
        assertTrue (sCtx + ": " + aErrors, aErrors.isEmpty ());

        // Honolulu does not match
        aErrors = _validate (_create (eType, aXsltProcessor, ZONE_HONOLULU));
        assertEquals (sCtx + ": " + aErrors, 2, aErrors.size ());
        assertEquals (sCtx + ": " + aErrors, "TZ-01", aErrors.get (0).getErrorID ());
        assertEquals (sCtx + ": " + aErrors, "TZ-02", aErrors.get (1).getErrorID ());
      }
  }

  @Test
  public void testIsTimeZoneSupported ()
  {
    for (final EValidationType eType : EValidationType.values ())
      assertEquals (eType.name (),
                    ValidationExecutorSchematron.isXsltProcessorSupported (eType),
                    ValidationExecutorSchematron.isTimeZoneSupported (eType));
    assertFalse (ValidationExecutorSchematron.isTimeZoneSupported (EValidationType.SCHEMATRON_PURE_XPATH2));

    // The pure XPath engine has no time zone
    final ValidationExecutorSchematron aPure = ValidationExecutorSchematronBuilder.pureXPath2 (_createSchematron ())
                                                                                  .build ();
    assertNull (aPure.getTimeZone ());
    try
    {
      ValidationExecutorSchematronBuilder.pureXPath2 (_createSchematron ()).timeZone (ZONE_RIYADH).build ();
      fail ();
    }
    catch (final IllegalArgumentException ex)
    {
      // expected
    }
  }

  @Test
  public void testCloneAndEquals ()
  {
    final ValidationExecutorSchematron aDefault = _create (EValidationType.SCHEMATRON_SCHXSLT2_XSLT3, null, null);
    assertNull (aDefault.getTimeZone ());

    final ValidationExecutorSchematron aExecutor = _create (EValidationType.SCHEMATRON_SCHXSLT2_XSLT3,
                                                            null,
                                                            ZONE_RIYADH);
    assertEquals (ZONE_RIYADH, aExecutor.getTimeZone ());

    final ValidationExecutorSchematron aCopy = new ValidationExecutorSchematronBuilder (aExecutor).build ();
    assertEquals (ZONE_RIYADH, aCopy.getTimeZone ());
    assertEquals (aExecutor, aCopy);
    assertEquals (aExecutor.hashCode (), aCopy.hashCode ());

    assertNotEquals (new ValidationExecutorSchematronBuilder (aExecutor).timeZone (ZONE_HONOLULU).build (), aExecutor);
    assertNotEquals (aDefault, aExecutor);

    // Builder copy
    assertEquals (ZONE_RIYADH, new ValidationExecutorSchematronBuilder (aExecutor).build ().getTimeZone ());
  }

  @Test
  public void testContextClock ()
  {
    // A fixed instant: 2026-01-01T22:00:00Z is already 2026-01-02 in Riyadh
    final Clock aFixedUTC = Clock.fixed (Instant.parse ("2026-01-01T22:00:00Z"), ZoneOffset.UTC);
    final IReadableResource aSch = new ReadableResourceString ("date.sch",
                                                               "<schema xmlns='http://purl.oclc.org/dsdl/schematron' queryBinding='xslt2'>" +
                                                                           "<pattern id='p'><rule context='/root'>" +
                                                                           "<assert id='D-01' test=\"starts-with(string(current-date()), '2026-01-02')\">Wrong date</assert>" +
                                                                           "</rule></pattern>" +
                                                                           "</schema>",
                                                               StandardCharsets.UTF_8);
    for (final ISchematronXsltProcessor aXsltProcessor : new ISchematronXsltProcessor [] { new SaxonXsltProcessor (),
                                                                                          new PhoxtrotXsltProcessor () })
    {
      final ValidationSourceXML aSource = ValidationSourceXML.create ("test", DOMReader.readXMLDOM ("<root />"));

      // The instant comes from the context, the time zone from the executor
      final ValidationExecutorSchematron aRiyadh = ValidationExecutorSchematronBuilder.schXslt2 (aSch)
                                                                                      .cacheSchematron (false)
                                                                                      .xsltProcessor (aXsltProcessor)
                                                                                      .timeZone (ZONE_RIYADH)
                                                                                      .build ();
      IErrorList aErrors = aRiyadh.applyValidation (aSource, ValidationContext.createDefault ().withClock (aFixedUTC))
                                  .getErrorList ();
      assertTrue (aXsltProcessor.getID () + ": " + aErrors, aErrors.isEmpty ());

      // Without a time zone of the executor, the zone of the context clock is used
      final ValidationExecutorSchematron aNoZone = ValidationExecutorSchematronBuilder.schXslt2 (aSch)
                                                                                      .cacheSchematron (false)
                                                                                      .xsltProcessor (aXsltProcessor)
                                                                                      .build ();
      aErrors = aNoZone.applyValidation (aSource, ValidationContext.createDefault ().withClock (aFixedUTC))
                       .getErrorList ();
      assertEquals (aXsltProcessor.getID () + ": " + aErrors, 1, aErrors.size ());
      assertEquals ("D-01", aErrors.getFirstOrNull ().getErrorID ());
    }
  }
}
