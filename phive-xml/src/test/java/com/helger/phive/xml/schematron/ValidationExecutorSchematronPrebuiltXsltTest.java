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
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.diagnostics.error.IError;
import com.helger.diagnostics.error.level.EErrorLevel;
import com.helger.diagnostics.error.list.IErrorList;
import com.helger.io.resource.IReadableResource;
import com.helger.io.resource.inmemory.ReadableResourceString;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.execute.ValidationContext;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.xml.source.ValidationSourceXML;
import com.helger.schematron.EXsltVersion;
import com.helger.schematron.api.xslt.processor.ISchematronXsltProcessor;
import com.helger.schematron.phoxtrot.PhoxtrotXsltProcessor;
import com.helger.schematron.saxon.SaxonXsltProcessor;
import com.helger.schematron.svrl.SVRLResourceError;
import com.helger.xml.serialize.read.DOMReader;
import com.helger.xml.transform.TransformError;

/**
 * Test the prebuilt XSLT validation types {@link EValidationType#SCHEMATRON_XSLT1},
 * {@link EValidationType#SCHEMATRON_XSLT2} and {@link EValidationType#SCHEMATRON_XSLT3}.
 *
 * @author Philip Helger
 */
public final class ValidationExecutorSchematronPrebuiltXsltTest
{
  private static final EValidationType [] PREBUILT_TYPES = { EValidationType.SCHEMATRON_XSLT1,
                                                             EValidationType.SCHEMATRON_XSLT2,
                                                             EValidationType.SCHEMATRON_XSLT3 };

  @NonNull
  private static IReadableResource _createXslt (@NonNull final EValidationType eType)
  {
    return _createXslt (eType.getXsltVersion ());
  }

  @NonNull
  private static IReadableResource _createXslt (@NonNull final EXsltVersion eXsltVersion)
  {
    // A minimal hand written SVRL creating XSLT in the provided version
    final String sVersion = eXsltVersion.getID ();
    return new ReadableResourceString ("ok-" + sVersion + ".xslt",
                                       "<xsl:stylesheet version='" +
                                                                   sVersion +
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
                                                                   "</xsl:template>" +
                                                                   "</xsl:stylesheet>",
                                       StandardCharsets.UTF_8);
  }

  @NonNull
  private static IErrorList _validate (@NonNull final ValidationExecutorSchematron aExecutor,
                                       @NonNull final String sXML)
  {
    final ValidationResult aResult = aExecutor.applyValidation (ValidationSourceXML.create ("test",
                                                                                            DOMReader.readXMLDOM (sXML)),
                                                                ValidationContext.createDefault (Locale.ROOT));
    return aResult.getErrorList ();
  }

  @Test
  public void testAllPrebuiltTypesAndProcessors ()
  {
    for (final EValidationType eType : PREBUILT_TYPES)
    {
      assertTrue (ValidationExecutorSchematron.isValidationTypeSupported (eType));
      assertTrue (ValidationExecutorSchematron.isXsltProcessorSupported (eType));
      assertTrue (ValidationExecutorSchematron.isParameterSupported (eType));
      assertTrue (ValidationExecutorSchematron.isTimeZoneSupported (eType));

      for (final ISchematronXsltProcessor aXsltProcessor : new ISchematronXsltProcessor [] { null,
                                                                                             new SaxonXsltProcessor (),
                                                                                             new PhoxtrotXsltProcessor () })
      {
        final ValidationExecutorSchematron aExecutor = new ValidationExecutorSchematronBuilder ().validationType (eType)
                                                                                                 .resource (_createXslt (eType))
                                                                                                 .cacheSchematron (false)
                                                                                                 .xsltProcessor (aXsltProcessor)
                                                                                                 .build ();
        final String sCtx = eType + " on " + (aXsltProcessor == null ? "default" : aXsltProcessor.getID ());

        IErrorList aErrors = _validate (aExecutor, "<root />");
        assertEquals (sCtx + ": " + aErrors, 1, aErrors.size ());
        assertEquals (sCtx + ": " + aErrors, "OK-01", aErrors.getFirstOrNull ().getErrorID ());

        aErrors = _validate (aExecutor, "<root ok='yes' />");
        assertTrue (sCtx + ": " + aErrors, aErrors.isEmpty ());
      }
    }
  }

  @Test
  public void testXsltVersionCheck ()
  {
    for (final EValidationType eType : PREBUILT_TYPES)
      for (final EXsltVersion eStylesheetVersion : EXsltVersion.values ())
        for (final ISchematronXsltProcessor aXsltProcessor : new ISchematronXsltProcessor [] { new SaxonXsltProcessor (),
                                                                                               new PhoxtrotXsltProcessor () })
        {
          final ValidationExecutorSchematron aExecutor = new ValidationExecutorSchematronBuilder ().validationType (eType)
                                                                                                   .resource (_createXslt (eStylesheetVersion))
                                                                                                   .cacheSchematron (false)
                                                                                                   .xsltProcessor (aXsltProcessor)
                                                                                                   .build ();
          final String sCtx = eStylesheetVersion + " as " + eType + " on " + aXsltProcessor.getID ();
          final IErrorList aErrors = _validate (aExecutor, "<root ok='yes' />");
          if (eStylesheetVersion.isLE (eType.getXsltVersion ()))
          {
            // Older stylesheets are run as well, XSLT 1.0 with the backwards compatible behaviour
            assertTrue (sCtx + ": " + aErrors, aErrors.isEmpty ());
          }
          else
          {
            // The stylesheet is newer than the validation type
            assertTrue (sCtx + ": " + aErrors, aErrors.containsAtLeastOneError ());
            assertTrue (sCtx + ": " + aErrors,
                        aErrors.containsAny (x -> x.getAsString (Locale.ROOT)
                                                   .contains ("declares XSLT " + eStylesheetVersion.getID ())));
          }
        }
  }

  @Test
  public void testStaticFactories ()
  {
    final IReadableResource aRes = _createXslt (EValidationType.SCHEMATRON_XSLT1);
    assertEquals (EValidationType.SCHEMATRON_XSLT1,
                  ValidationExecutorSchematronBuilder.xslt1 (aRes)
                                                     .build ()
                                                     .getValidationArtefact ()
                                                     .getValidationType ());
    assertEquals (EValidationType.SCHEMATRON_XSLT3,
                  ValidationExecutorSchematronBuilder.xslt3 (aRes)
                                                     .build ()
                                                     .getValidationArtefact ()
                                                     .getValidationType ());
  }

  @Test
  public void testSaxonWarningIsATypedTransformError ()
  {
    // The unused variable results in the Saxon warning SXWN9001 - it is kept in the result, but can
    // be told apart from the Schematron findings by its type
    final IReadableResource aRes = new ReadableResourceString ("warn.xslt",
                                                               "<xsl:stylesheet version='2.0' xmlns:xsl='http://www.w3.org/1999/XSL/Transform' xmlns:svrl='http://purl.oclc.org/dsdl/svrl'>" +
                                                                            "<xsl:template match='/'>" +
                                                                            "<svrl:schematron-output>" +
                                                                            "<svrl:active-pattern id='p' />" +
                                                                            "<xsl:apply-templates select='/root' />" +
                                                                            "</svrl:schematron-output>" +
                                                                            "</xsl:template>" +
                                                                            "<xsl:template match='/root'>" +
                                                                            "<svrl:fired-rule context='/root' />" +
                                                                            "<svrl:failed-assert id='OK-01' test='@ok' location='/root'>" +
                                                                            "<svrl:text>Attribute ok is missing</svrl:text>" +
                                                                            "</svrl:failed-assert>" +
                                                                            "<xsl:if test='true()'><xsl:variable name='unused' select='1' /></xsl:if>" +
                                                                            "</xsl:template>" +
                                                                            "</xsl:stylesheet>",
                                                               StandardCharsets.UTF_8);
    final ValidationExecutorSchematron aExecutor = new ValidationExecutorSchematronBuilder ().validationType (EValidationType.SCHEMATRON_XSLT2)
                                                                                             .resource (aRes)
                                                                                             .cacheSchematron (false)
                                                                                             .xsltProcessor (new SaxonXsltProcessor ())
                                                                                             .build ();
    final IErrorList aErrors = _validate (aExecutor, "<root />");
    assertEquals (aErrors.toString (), 2, aErrors.size ());

    final IError aWarning = aErrors.findFirst (x -> x instanceof TransformError);
    assertNotNull (aErrors.toString (), aWarning);
    assertSame (EErrorLevel.WARN, aWarning.getErrorLevel ());
    assertEquals ("SXWN9001", aWarning.getErrorID ());

    final IError aFinding = aErrors.findFirst (x -> x instanceof SVRLResourceError);
    assertNotNull (aErrors.toString (), aFinding);
    assertEquals ("OK-01", aFinding.getErrorID ());
  }
}
