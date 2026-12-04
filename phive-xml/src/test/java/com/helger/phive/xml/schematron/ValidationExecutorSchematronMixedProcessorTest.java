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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.diagnostics.error.IError;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.io.resource.IReadableResource;
import com.helger.io.resource.inmemory.ReadableResourceString;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.execute.ValidationContext;
import com.helger.phive.api.execute.ValidationExecutionManager;
import com.helger.phive.api.executorset.ValidationExecutorSet;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatus;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.xml.source.IValidationSourceXML;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.schematron.EXsltVersion;
import com.helger.schematron.api.xslt.processor.ISchematronXsltProcessor;
import com.helger.schematron.phoxtrot.PhoxtrotXsltProcessor;
import com.helger.schematron.saxon.SaxonXsltProcessor;
import com.helger.xml.serialize.read.DOMReader;

/**
 * Checks that Saxon and phoxtrot can be mixed with different XSLT versions per validation artefact
 * within a single validation executor set, with the Schematron cache enabled and from multiple
 * threads.
 *
 * @author Philip Helger
 */
public final class ValidationExecutorSchematronMixedProcessorTest
{
  private static final String SAXON_VENDOR = "Saxonica";

  /** A layer and the processor it is expected to run on */
  private record Layer (ValidationExecutorSchematron executor, boolean saxon)
  {}

  @NonNull
  private static IReadableResource _createSchematron (@NonNull final String sQueryBinding)
  {
    // The report shows the XSLT processor that really runs the layer
    return new ReadableResourceString ("mixed-" + sQueryBinding + ".sch",
                                       "<schema xmlns='http://purl.oclc.org/dsdl/schematron' queryBinding='" +
                                                                          sQueryBinding +
                                                                          "'>" +
                                                                          // SchXslt2 needs the
                                                                          // prefix of
                                                                          // system-property
                                                                          // declared; SchXslt
                                                                          // for XSLT 1 cannot
                                                                          // declare the XSLT
                                                                          // namespace
                                                                          ("xslt2".equals (sQueryBinding) ? "<ns prefix='xsl' uri='http://www.w3.org/1999/XSL/Transform'/>"
                                                                                                          : "") +
                                                                          "<pattern id='p'><rule context='/root'>" +
                                                                          "<assert id='OK-01' test='@ok'>Attribute ok is missing</assert>" +
                                                                          "<report id='VENDOR' test='true()'>Vendor <value-of select=\"system-property('xsl:vendor')\"/></report>" +
                                                                          "</rule></pattern>" +
                                                                          "</schema>",
                                       StandardCharsets.UTF_8);
  }

  @NonNull
  private static IReadableResource _createXslt (@NonNull final EXsltVersion eVersion)
  {
    // A minimal hand written SVRL creating XSLT in the provided version
    return new ReadableResourceString ("mixed-" + eVersion.getID () + ".xslt",
                                       "<xsl:stylesheet version='" +
                                                                               eVersion.getID () +
                                                                               "' xmlns:xsl='http://www.w3.org/1999/XSL/Transform' xmlns:svrl='http://purl.oclc.org/dsdl/svrl'>" +
                                                                               "<xsl:template match='/'>" +
                                                                               "<svrl:schematron-output>" +
                                                                               "<svrl:active-pattern id='p' />" +
                                                                               "<xsl:apply-templates select='/root' />" +
                                                                               "</svrl:schematron-output>" +
                                                                               "</xsl:template>" +
                                                                               "<xsl:template match='/root'>" +
                                                                               "<svrl:fired-rule context='/root' />" +
                                                                               "<xsl:if test='not(@ok)'>" +
                                                                               "<svrl:failed-assert id='OK-01' test='@ok' location='/root'>" +
                                                                               "<svrl:text>Attribute ok is missing</svrl:text>" +
                                                                               "</svrl:failed-assert>" +
                                                                               "</xsl:if>" +
                                                                               "<svrl:successful-report id='VENDOR' test='true()' location='/root'>" +
                                                                               "<svrl:text>Vendor <xsl:value-of select=\"system-property('xsl:vendor')\"/></svrl:text>" +
                                                                               "</svrl:successful-report>" +
                                                                               "</xsl:template>" +
                                                                               "</xsl:stylesheet>",
                                       StandardCharsets.UTF_8);
  }

  @NonNull
  private static Layer _layer (@NonNull final EValidationType eType,
                               @NonNull final IReadableResource aRes,
                               final boolean bSaxon)
  {
    final ISchematronXsltProcessor aXsltProcessor = bSaxon ? new SaxonXsltProcessor () : new PhoxtrotXsltProcessor ();
    // The Schematron cache is enabled by default
    return new Layer (new ValidationExecutorSchematronBuilder ().validationType (eType)
                                                                .resource (aRes)
                                                                .xsltProcessor (aXsltProcessor)
                                                                .build (), bSaxon);
  }

  @NonNull
  private static List <Layer> _createLayers ()
  {
    final IReadableResource aSchXslt1 = _createSchematron ("xslt");
    final IReadableResource aSchXslt2 = _createSchematron ("xslt2");
    final List <Layer> ret = new ArrayList <> ();

    // Schematron converted to XSLT 1.0, 2.0 and 3.0
    ret.add (_layer (EValidationType.SCHEMATRON_PURE_XSLT1, aSchXslt1, false));
    ret.add (_layer (EValidationType.SCHEMATRON_PURE_XSLT2, aSchXslt2, true));
    ret.add (_layer (EValidationType.SCHEMATRON_PURE_XSLT3, aSchXslt2, false));
    ret.add (_layer (EValidationType.SCHEMATRON_SCHXSLT1_XSLT1, aSchXslt1, true));
    ret.add (_layer (EValidationType.SCHEMATRON_SCH_ISO_XSLT2, aSchXslt2, false));
    ret.add (_layer (EValidationType.SCHEMATRON_SCHXSLT1_XSLT2, aSchXslt2, true));
    ret.add (_layer (EValidationType.SCHEMATRON_SCHXSLT2_XSLT3, aSchXslt2, false));

    // Prebuilt XSLT 1.0, 2.0 and 3.0, and XSLT 1.0 with the backwards compatible behaviour
    ret.add (_layer (EValidationType.SCHEMATRON_XSLT1, _createXslt (EXsltVersion.XSLT_1_0), false));
    ret.add (_layer (EValidationType.SCHEMATRON_XSLT2, _createXslt (EXsltVersion.XSLT_2_0), true));
    ret.add (_layer (EValidationType.SCHEMATRON_XSLT3, _createXslt (EXsltVersion.XSLT_3_0), false));
    ret.add (_layer (EValidationType.SCHEMATRON_XSLT3, _createXslt (EXsltVersion.XSLT_1_0), true));

    // The same artefacts on the other processor, to check that the cache entries are separated
    ret.add (_layer (EValidationType.SCHEMATRON_PURE_XSLT3, aSchXslt2, true));
    ret.add (_layer (EValidationType.SCHEMATRON_PURE_XSLT1, aSchXslt1, true));
    ret.add (_layer (EValidationType.SCHEMATRON_XSLT2, _createXslt (EXsltVersion.XSLT_2_0), false));
    return ret;
  }

  private static void _checkResults (@NonNull final List <Layer> aLayers,
                                     @NonNull final ValidationResultList aResults,
                                     final boolean bExpectAssert)
  {
    assertEquals (aLayers.size (), aResults.size ());
    for (int i = 0; i < aLayers.size (); ++i)
    {
      final Layer aLayer = aLayers.get (i);
      final ValidationResult aResult = aResults.get (i);
      final String sCtx = "Layer " +
                          i +
                          " " +
                          aLayer.executor ().getValidationArtefact ().getValidationType () +
                          " on " +
                          (aLayer.saxon () ? "Saxon" : "phoxtrot") +
                          ": " +
                          aResult.getErrorList ();
      assertFalse (sCtx, aResult.getValidity ().isSkipped ());

      // Exactly the assertion (if expected) and the vendor report
      assertEquals (sCtx, bExpectAssert ? 2 : 1, aResult.getErrorList ().size ());
      assertTrue (sCtx, bExpectAssert == aResult.getErrorList ().containsAny (x -> "OK-01".equals (x.getErrorID ())));

      // The layer really runs on the selected XSLT processor
      final IError aVendor = aResult.getErrorList ().findFirst (x -> "VENDOR".equals (x.getErrorID ()));
      assertNotNull (sCtx, aVendor);
      final String sVendorText = aVendor.getErrorText (Locale.ROOT);
      assertNotNull (sCtx, sVendorText);
      assertTrue (sCtx, sVendorText.startsWith ("Vendor "));
      assertTrue (sCtx, sVendorText.length () > "Vendor ".length ());
      assertEquals (sCtx, Boolean.valueOf (aLayer.saxon ()), Boolean.valueOf (sVendorText.contains (SAXON_VENDOR)));
    }
  }

  @NonNull
  private static ValidationResultList _validate (@NonNull final ValidationExecutionManager <IValidationSourceXML> aMgr,
                                                 @NonNull final String sXML)
  {
    return aMgr.executeValidation (ValidationSourceXML.create ("test", DOMReader.readXMLDOM (sXML)),
                                   ValidationContext.createDefault (Locale.ROOT));
  }

  @Test
  public void testMixedInOneVES () throws Exception
  {
    final List <Layer> aLayers = _createLayers ();
    final ValidationExecutorSet <IValidationSourceXML> aVES = ValidationExecutorSet.create (DVRCoordinate.create ("g",
                                                                                                                  "mixed",
                                                                                                                  "1"),
                                                                                            "Mixed processors and XSLT versions",
                                                                                            ValidationExecutorSetStatus.createValidNow (),
                                                                                            aLayers.stream ()
                                                                                                   .map (Layer::executor)
                                                                                                   .toList ());
    final ValidationExecutionManager <IValidationSourceXML> aMgr = new ValidationExecutionManager <> (aVES);

    // First run compiles and fills the cache, the second run uses it
    for (int nRun = 0; nRun < 2; ++nRun)
    {
      _checkResults (aLayers, _validate (aMgr, "<root />"), true);
      _checkResults (aLayers, _validate (aMgr, "<root ok='yes' />"), false);
    }

    // The shared executors from multiple threads at the same time
    final ExecutorService aES = Executors.newFixedThreadPool (4);
    try
    {
      final List <Future <?>> aFutures = new ArrayList <> ();
      for (int i = 0; i < 16; ++i)
      {
        final boolean bInvalid = (i % 2) == 0;
        aFutures.add (aES.submit (() -> _checkResults (aLayers,
                                                       _validate (aMgr, bInvalid ? "<root />" : "<root ok='yes' />"),
                                                       bInvalid)));
      }
      // Rethrows assertion errors of the threads
      for (final Future <?> aFuture : aFutures)
        aFuture.get ();
    }
    finally
    {
      aES.shutdown ();
    }
  }
}
