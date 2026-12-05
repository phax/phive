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
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.nio.charset.StandardCharsets;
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
 * Test class for the XSLT processor selection and the engines added with ph-schematron 11 in class
 * {@link ValidationExecutorSchematron}.
 *
 * @author Philip Helger
 */
public final class ValidationExecutorSchematronXsltProcessorTest
{
  private static final EValidationType [] XSLT_TYPES = { EValidationType.SCHEMATRON_PURE_XSLT1,
                                                         EValidationType.SCHEMATRON_PURE_XSLT2,
                                                         EValidationType.SCHEMATRON_PURE_XSLT3,
                                                         EValidationType.SCHEMATRON_SCH_ISO_XSLT2,
                                                         EValidationType.SCHEMATRON_SCHXSLT1_XSLT1,
                                                         EValidationType.SCHEMATRON_SCHXSLT1_XSLT2,
                                                         EValidationType.SCHEMATRON_SCHXSLT2_XSLT3 };

  @NonNull
  private static IReadableResource _createSchematron (@NonNull final String sQueryBinding)
  {
    return new ReadableResourceString ("ok-" + sQueryBinding + ".sch",
                                       "<schema xmlns='http://purl.oclc.org/dsdl/schematron' queryBinding='" +
                                                                       sQueryBinding +
                                                                       "'>" +
                                                                       "<pattern id='p'><rule context='/root'><assert id='OK-01' test='@ok'>Attribute ok is missing</assert></rule></pattern>" +
                                                                       "</schema>",
                                       StandardCharsets.UTF_8);
  }

  @NonNull
  private static ValidationExecutorSchematron _create (@NonNull final EValidationType eType,
                                                       @Nullable final ISchematronXsltProcessor aXsltProcessor)
  {
    // SchXslt for XSLT 1 only accepts the query binding "xslt"
    final boolean bXslt1 = eType == EValidationType.SCHEMATRON_SCHXSLT1_XSLT1 ||
                           eType == EValidationType.SCHEMATRON_PURE_XSLT1;
    return new ValidationExecutorSchematronBuilder ().validationType (eType)
                                                     .resource (_createSchematron (bXslt1 ? "xslt" : "xslt2"))
                                                     .cacheSchematron (false)
                                                     .xsltProcessor (aXsltProcessor)
                                                     .build ();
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
  public void testAllXsltTypesAndProcessors ()
  {
    for (final EValidationType eType : XSLT_TYPES)
      for (final ISchematronXsltProcessor aXsltProcessor : new ISchematronXsltProcessor [] { null,
                                                                                             new SaxonXsltProcessor (),
                                                                                             new PhoxtrotXsltProcessor () })
      {
        final ValidationExecutorSchematron aExecutor = _create (eType, aXsltProcessor);
        final String sCtx = eType + " on " + (aXsltProcessor == null ? "default" : aXsltProcessor.getID ());

        IErrorList aErrors = _validate (aExecutor, "<root />");
        assertEquals (sCtx + ": " + aErrors, 1, aErrors.size ());
        assertEquals (sCtx + ": " + aErrors, "OK-01", aErrors.getFirstOrNull ().getErrorID ());

        aErrors = _validate (aExecutor, "<root ok='yes' />");
        assertTrue (sCtx + ": " + aErrors, aErrors.isEmpty ());
      }
  }

  @Test
  public void testIsXsltProcessorSupported ()
  {
    for (final EValidationType eType : XSLT_TYPES)
      assertTrue (eType.name (), ValidationExecutorSchematron.isXsltProcessorSupported (eType));
    assertTrue (ValidationExecutorSchematron.isXsltProcessorSupported (EValidationType.SCHEMATRON_XSLT2));
    assertTrue (ValidationExecutorSchematron.isXsltProcessorSupported (EValidationType.SCHEMATRON_OIOUBL));
    assertFalse (ValidationExecutorSchematron.isXsltProcessorSupported (EValidationType.SCHEMATRON_PURE_XPATH2));
    assertFalse (ValidationExecutorSchematron.isXsltProcessorSupported (EValidationType.XSD));

    // The pure XPath engine has no XSLT processor
    final ValidationExecutorSchematron aPure = ValidationExecutorSchematronBuilder.pureXPath2 (_createSchematron ("xslt2"))
                                                                                  .build ();
    assertNull (aPure.getXsltProcessor ());
    try
    {
      ValidationExecutorSchematronBuilder.pureXPath2 (_createSchematron ("xslt2"))
                                         .xsltProcessor (new SaxonXsltProcessor ())
                                         .build ();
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
    final ValidationExecutorSchematron aDefault = _create (EValidationType.SCHEMATRON_SCHXSLT2_XSLT3, null);
    assertNull (aDefault.getXsltProcessor ());
    assertEquals ("saxon", ValidationExecutorSchematron.DEFAULT_XSLT_PROCESSOR_ID);

    final ISchematronXsltProcessor aPhoxtrot = new PhoxtrotXsltProcessor ();
    final ValidationExecutorSchematron aExecutor = _create (EValidationType.SCHEMATRON_SCHXSLT2_XSLT3, aPhoxtrot);
    assertSame (aPhoxtrot, aExecutor.getXsltProcessor ());

    final ValidationExecutorSchematron aCopy = new ValidationExecutorSchematronBuilder (aExecutor).build ();
    assertSame (aPhoxtrot, aCopy.getXsltProcessor ());
    assertEquals (aExecutor, aCopy);
    assertEquals (aExecutor.hashCode (), aCopy.hashCode ());

    // Equality is based on the processor ID
    assertEquals (new ValidationExecutorSchematronBuilder (aExecutor).xsltProcessor (new PhoxtrotXsltProcessor ())
                                                                     .build (), aExecutor);
    assertNotEquals (new ValidationExecutorSchematronBuilder (aExecutor).xsltProcessor (new SaxonXsltProcessor ())
                                                                        .build (), aExecutor);
    assertNotEquals (aDefault, aExecutor);

    // No XSLT processor behaves like the default one
    assertEquals (aDefault,
                  new ValidationExecutorSchematronBuilder (aDefault).xsltProcessor (new SaxonXsltProcessor ())
                                                                    .build ());

    // Builder copy
    assertSame (aPhoxtrot, new ValidationExecutorSchematronBuilder (aExecutor).build ().getXsltProcessor ());
  }

  @Test
  public void testBuilderFactories ()
  {
    final IReadableResource aRes = _createSchematron ("xslt");
    assertEquals (EValidationType.SCHEMATRON_PURE_XSLT3,
                  ValidationExecutorSchematronBuilder.pureXslt3 (aRes)
                                                     .build ()
                                                     .getValidationArtefact ()
                                                     .getValidationType ());
    assertEquals (EValidationType.SCHEMATRON_SCHXSLT1_XSLT1,
                  ValidationExecutorSchematronBuilder.schXslt1Xslt1 (aRes)
                                                     .build ()
                                                     .getValidationArtefact ()
                                                     .getValidationType ());
  }
}
