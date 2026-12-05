/*
 * Copyright (C) 2026 Philip Helger (www.helger.com)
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
package com.helger.phive.result.pdf;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.util.Locale;

import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentNameDictionary;
import org.apache.pdfbox.pdmodel.common.filespecification.PDComplexFileSpecification;
import org.apache.pdfbox.text.PDFTextStripper;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.junit.Test;
import org.verapdf.pdfa.flavours.PDFAFlavour;

import com.helger.base.io.streamprovider.ByteArrayInputStreamProvider;
import com.helger.base.location.SimpleLocation;
import com.helger.collection.commons.ICommonsList;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.api.version.DVRVersionException;
import com.helger.io.file.SimpleFileIO;
import com.helger.io.resource.ClassPathResource;
import com.helger.pdflayout.base.PLColor;
import com.helger.pdflayout.pdfa.EPdfAFRelationship;
import com.helger.pdflayout.pdfa.EPdfALevel;
import com.helger.pdflayout.pdfa.PdfAssociatedFile;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.artefact.ValidationArtefact;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.executorset.ValidationExecutorSet;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatus;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.result.ValidationSourceDocument;
import com.helger.phive.api.result.label.EPhiveResultLabel;
import com.helger.phive.api.validity.EExtendedValidity;

/**
 * Test class for class {@link PhivePdfHelper}. The created PDFs are written to
 * <code>target/pdf</code>.
 *
 * @author Philip Helger
 */
public final class PhivePdfHelperTest
{
  private static final String SOURCE_DATA = "<invoice>\n" +
                                            "\t<id>123</id>\n" +
                                            "  <total>100.00</total>\n" +
                                            "  <note>Grüße &amp; Ünïcödé</note>\n" +
                                            "</invoice>";

  @NonNull
  private static ValidationSourceDocument _createSourceDocument ()
  {
    return ValidationSourceDocument.create (SOURCE_DATA.getBytes (StandardCharsets.UTF_8),
                                            "invoice.xml",
                                            "application/xml",
                                            "The validated document");
  }

  @Nullable
  private static PDComplexFileSpecification _getEmbeddedFileSpec (@NonNull final PDDocument aDoc,
                                                                  @NonNull final String sName) throws Exception
  {
    final PDDocumentNameDictionary aNames = aDoc.getDocumentCatalog ().getNames ();
    if (aNames == null || aNames.getEmbeddedFiles () == null || aNames.getEmbeddedFiles ().getNames () == null)
      return null;
    return aNames.getEmbeddedFiles ().getNames ().get (sName);
  }

  private static boolean _hasEmbeddedFile (final byte @NonNull [] aPdf, @NonNull final String sName) throws Exception
  {
    try (final PDDocument aDoc = Loader.loadPDF (aPdf))
    {
      return _getEmbeddedFileSpec (aDoc, sName) != null;
    }
  }

  @NonNull
  private static String _getEmbeddedFileMimeType (final byte @NonNull [] aPdf,
                                                  @NonNull final String sName) throws Exception
  {
    try (final PDDocument aDoc = Loader.loadPDF (aPdf))
    {
      return _getEmbeddedFileSpec (aDoc, sName).getEmbeddedFile ().getSubtype ();
    }
  }

  private static byte @NonNull [] _getEmbeddedFileContent (final byte @NonNull [] aPdf,
                                                           @NonNull final String sName) throws Exception
  {
    try (final PDDocument aDoc = Loader.loadPDF (aPdf))
    {
      return _getEmbeddedFileSpec (aDoc, sName).getEmbeddedFile ().toByteArray ();
    }
  }

  private static void _assertPdfA (final byte @NonNull [] aPdf) throws Exception
  {
    final ICommonsList <String> aErrors = PdfAValidatorHelper.validate (aPdf, null);
    assertTrue (String.join ("\n", aErrors), aErrors.isEmpty ());
  }

  @NonNull
  private static PdfAssociatedFile _createSourceFile ()
  {
    return new PdfAssociatedFile (SOURCE_DATA.getBytes (StandardCharsets.UTF_8),
                                  "source.xml",
                                  "text/xml",
                                  "The validated document",
                                  EPdfAFRelationship.SOURCE);
  }

  @NonNull
  private static IValidationExecutorSet <?> _createVES (final boolean bDeprecated) throws DVRVersionException
  {
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");
    return new ValidationExecutorSet <> (aVESID,
                                         "My Test VES",
                                         ValidationExecutorSetStatus.createDeprecatedNow (bDeprecated));
  }

  @NonNull
  private static ValidationResultList _createEmptyVRL ()
  {
    return ValidationResultList.createNoSource ().setValidationDuration (Duration.ofMillis (78));
  }

  @NonNull
  private static ValidationResultList _createVRLWithErrors (final boolean bWithLocation)
  {
    final ErrorList aErrorList = new ErrorList ();
    aErrorList.add (SingleError.builderError ()
                               .errorID ("ERR-001")
                               .errorFieldName ("/Invoice/cac:AccountingSupplierParty/cac:Party/cac:PartyLegalEntity/cbc:RegistrationName")
                               .errorText ("Value is missing")
                               .errorLocation (bWithLocation ? new SimpleLocation ("test.xml", 10, 5) : null)
                               .build ());
    aErrorList.add (SingleError.builderWarn ().errorID ("WARN-001").errorText ("Deprecated element used").build ());
    aErrorList.add (SingleError.builderInfo ().errorID ("INFO-001").errorText ("Just for your information").build ());

    final ValidationResultList ret = _createEmptyVRL ();
    ret.add (new ValidationResult (new ValidationArtefact (EValidationType.XSD,
                                                           new ClassPathResource ("test/dummy.xsd")),
                                   aErrorList,
                                   EExtendedValidity.INVALID,
                                   Duration.ofMillis (42)));
    ret.add (ValidationResult.createSkippedResult (new ValidationArtefact (EValidationType.SCHEMATRON_XSLT2,
                                                                           new ClassPathResource ("test/dummy.xslt"))));
    return ret;
  }

  @NonNull
  private static String _getText (final byte @NonNull [] aPdf) throws Exception
  {
    try (final PDDocument aDoc = Loader.loadPDF (aPdf))
    {
      return new PDFTextStripper ().getText (aDoc);
    }
  }

  private static byte @NonNull [] _render (@NonNull final PhivePdfHelper aHelper,
                                           @NonNull final ValidationResultList aVRL,
                                           @NonNull final String sName) throws Exception
  {
    final byte [] ret = aHelper.createPdfBytes (aVRL);
    assertNotNull (ret);
    SimpleFileIO.writeFile (new File ("target/pdf/" + sName + ".pdf"), ret);
    return ret;
  }

  @Test
  public void testEmptyResultList () throws Exception
  {
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).ves (_createVES (false)), _createEmptyVRL (), "empty");
    final String sText = _getText (aPdf);
    assertTrue (sText, sText.contains ("Validation Result"));
    assertTrue (sText, sText.contains ("Validated at"));
    // No character may be missing in the fonts
    assertFalse (sText, sText.contains ("?"));
    assertTrue (sText, sText.contains ("group:art:1"));
    assertTrue (sText, sText.contains ("My Test VES"));
    assertTrue (sText, sText.contains ("Success"));
    assertTrue (sText, sText.contains ("Page 1 of 1"));
    assertTrue (sText, sText.contains ("open source library"));
    assertFalse (sText, sText.contains ("Validated by"));
    assertFalse (sText, sText.contains ("Source Data"));
  }

  @Test
  public void testWithErrors () throws Exception
  {
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).ves (_createVES (true))
                                                                .errorTestExtractor ((err,
                                                                                      loc) -> "//invoice/id != ''"),
                                  _createVRLWithErrors (true),
                                  "errors");
    final String sText = _getText (aPdf);
    assertTrue (sText, sText.contains ("Deprecated"));
    assertTrue (sText, sText.contains ("Validation Layer #1"));
    assertTrue (sText, sText.contains ("Validation Layer #2"));
    assertTrue (sText, sText.contains ("Skipped"));
    assertTrue (sText, sText.contains ("ERR-001"));
    assertTrue (sText, sText.contains ("Value is missing"));
    assertTrue (sText, sText.contains ("WARN-001"));
    assertTrue (sText, sText.contains ("INFO-001"));
    assertTrue (sText, sText.contains ("Location"));
    assertTrue (sText, sText.contains ("test.xml:10:5"));
    assertTrue (sText, sText.contains ("Test"));
    // The test column is narrow, so the test expression is wrapped
    assertTrue (sText, sText.contains ("//invoice/id !="));
  }

  @Test
  public void testNoLocationColumnIfEmpty () throws Exception
  {
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US), _createVRLWithErrors (false), "no-location");
    final String sText = _getText (aPdf);
    assertTrue (sText, sText.contains ("ERR-001"));
    assertFalse (sText, sText.contains ("Location"));
    assertFalse (sText, sText.contains ("Applied Validation Executor Set"));
  }

  @Test
  public void testGermanWithVendorAndSourceData () throws Exception
  {
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.GERMANY).ves (_createVES (false))
                                                                     .vendor ("ACME Validator",
                                                                              "https://acme.example.org")
                                                                     .sourceData (SOURCE_DATA),
                                  _createVRLWithErrors (true),
                                  "german");
    final String sText = _getText (aPdf);
    assertTrue (sText, sText.contains ("Validierungsergebnis"));
    assertTrue (sText, sText.contains ("Validiert durch"));
    assertTrue (sText, sText.contains ("ACME Validator"));
    assertTrue (sText, sText.contains ("Quelldaten"));
    assertTrue (sText, sText.contains ("<id>123</id>"));
    assertTrue (sText, sText.contains ("Grüße &amp; Ünïcödé"));
    assertTrue (sText, sText.contains ("Seite 1 von "));
    assertTrue (sText, sText.contains ("Open-Source-Bibliothek"));
  }

  @Test
  public void testNoFooterAndCustomLabel () throws Exception
  {
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).showFooter (false)
                                                                .vendor ("ACME Validator", null)
                                                                .label (EPhiveResultLabel.VALIDATION_RESULT,
                                                                        "My Report"), _createEmptyVRL (), "no-footer");
    final String sText = _getText (aPdf);
    assertTrue (sText, sText.contains ("My Report"));
    assertTrue (sText, sText.contains ("Validated by: ACME Validator"));
    assertFalse (sText, sText.contains ("open source library"));
    // Page numbers are always shown
    assertTrue (sText, sText.contains ("Page 1 of 1"));
  }

  @Test
  public void testManyPages () throws Exception
  {
    final StringBuilder aSB = new StringBuilder ();
    for (int i = 0; i < 500; ++i)
      aSB.append ("<line number='").append (i).append ("'>Some content of line ").append (i).append ("</line>\n");

    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).ves (_createVES (false)).sourceData (aSB.toString ()),
                                  _createVRLWithErrors (true),
                                  "many-pages");
    try (final PDDocument aDoc = Loader.loadPDF (aPdf))
    {
      final int nPages = aDoc.getNumberOfPages ();
      assertTrue (nPages > 3);
      final String sText = new PDFTextStripper ().getText (aDoc);
      assertTrue (sText, sText.contains ("Page 1 of " + nPages));
      assertTrue (sText, sText.contains ("Page " + nPages + " of " + nPages));
      assertTrue (sText, sText.contains ("Some content of line 499"));
    }
  }

  @Test
  public void testAllPdfALevels () throws Exception
  {
    final ZonedDateTime aCreationDT = ZonedDateTime.of (2026, 11, 27, 12, 0, 0, 0, ZoneOffset.UTC);
    for (final EPdfALevel eLevel : EPdfALevel.values ())
    {
      final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).ves (_createVES (false))
                                                                  .vendor ("ACME Validator", "https://acme.example.org")
                                                                  .sourceData (SOURCE_DATA)
                                                                  .pdfALevel (eLevel)
                                                                  .documentCreationDateTime (aCreationDT),
                                    _createVRLWithErrors (true),
                                    "pdfa-" + eLevel.getID ());
      assertEquals (eLevel.getID (), PdfAValidatorHelper.getDeclaredFlavourID (aPdf));
      final ICommonsList <String> aErrors = PdfAValidatorHelper.validate (aPdf, null);
      assertTrue (eLevel.getID () + ":\n" + String.join ("\n", aErrors), aErrors.isEmpty ());
    }
  }

  @Test
  public void testPdfUA () throws Exception
  {
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).ves (_createVES (false))
                                                                .sourceData (SOURCE_DATA)
                                                                .validationSourceDocument (_createSourceDocument ())
                                                                .pdfALevel (EPdfALevel.PDF_A_3A)
                                                                .pdfUA (true), _createVRLWithErrors (true), "pdfua");
    ICommonsList <String> aErrors = PdfAValidatorHelper.validate (aPdf, null);
    assertTrue (String.join ("\n", aErrors), aErrors.isEmpty ());
    aErrors = PdfAValidatorHelper.validate (aPdf, PDFAFlavour.PDFUA_1);
    assertTrue (String.join ("\n", aErrors), aErrors.isEmpty ());
  }

  @Test
  public void testPdfA3WithSourceAttachment () throws Exception
  {
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).pdfALevel (EPdfALevel.PDF_A_3B)
                                                                .addAssociatedFile (new PdfAssociatedFile (SOURCE_DATA.getBytes (StandardCharsets.UTF_8),
                                                                                                           "source.xml",
                                                                                                           "text/xml",
                                                                                                           "The validated document",
                                                                                                           EPdfAFRelationship.SOURCE)),
                                  _createVRLWithErrors (true),
                                  "pdfa3-attachment");
    final ICommonsList <String> aErrors = PdfAValidatorHelper.validate (aPdf, null);
    assertTrue (String.join ("\n", aErrors), aErrors.isEmpty ());
    try (final PDDocument aDoc = Loader.loadPDF (aPdf))
    {
      assertNotNull (aDoc.getDocumentCatalog ().getNames ().getEmbeddedFiles ().getNames ().get ("source.xml"));
    }
  }

  @Test
  public void testAssociatedFileIsNoSourceDocument () throws Exception
  {
    // Associated files are embedded as they are, also with relationship SOURCE, but they do not
    // create a "Source Document" section
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).addAssociatedFile (_createSourceFile ())
                                                                .addAssociatedFile (new PdfAssociatedFile (new byte [] { 1 },
                                                                                                           "other.xml",
                                                                                                           "text/xml",
                                                                                                           null,
                                                                                                           EPdfAFRelationship.SOURCE)),
                                  _createEmptyVRL (),
                                  "associated-file-only");
    assertFalse (_getText (aPdf).contains ("Source Document"));
    assertTrue (_hasEmbeddedFile (aPdf, "source.xml"));
    assertTrue (_hasEmbeddedFile (aPdf, "other.xml"));
  }

  @Test
  public void testSourceDocumentWithSameNameAsAssociatedFile () throws Exception
  {
    // The explicitly added file wins, the PDF is still created
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).validationSourceDocument (ValidationSourceDocument.create (SOURCE_DATA.getBytes (StandardCharsets.UTF_8),
                                                                                                                            "source.xml",
                                                                                                                            "application/xml",
                                                                                                                            null))
                                                                .addAssociatedFile (_createSourceFile ())
                                                                .pdfALevel (EPdfALevel.PDF_A_3B),
                                  _createEmptyVRL (),
                                  "source-document-same-name");
    assertTrue (_getText (aPdf).contains ("Source Document"));
    // The explicitly added file with MIME type "text/xml" is embedded, not the source document
    assertEquals ("text/xml", _getEmbeddedFileMimeType (aPdf, "source.xml"));
    _assertPdfA (aPdf);
  }

  @Test
  public void testSourceDocumentAndAssociatedFile () throws Exception
  {
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).ves (_createVES (false))
                                                                .validationSourceDocument (_createSourceDocument ())
                                                                .addAssociatedFile (new PdfAssociatedFile (new byte [] { 1 },
                                                                                                           "other.bin",
                                                                                                           "application/octet-stream",
                                                                                                           null,
                                                                                                           EPdfAFRelationship.SOURCE))
                                                                .pdfALevel (EPdfALevel.PDF_A_3B),
                                  _createVRLWithErrors (true),
                                  "source-document");
    final String sText = _getText (aPdf);
    final byte [] aSrc = SOURCE_DATA.getBytes (StandardCharsets.UTF_8);
    assertTrue (sText, sText.contains ("Source Document"));
    assertTrue (sText, sText.contains ("File Name: invoice.xml"));
    assertTrue (sText, sText.contains ("Description: The validated document"));
    assertTrue (sText, sText.contains ("Size: " + aSrc.length + " bytes"));
    assertTrue (sText, sText.contains (ValidationSourceDocument.getSha256Hex (aSrc)));
    // The associated file is not shown
    assertFalse (sText, sText.contains ("other.bin"));
    // Shown before the summary
    assertTrue (sText, sText.indexOf ("Source Document") < sText.indexOf ("Overall Result"));
    // Both are embedded
    assertArrayEquals (aSrc, _getEmbeddedFileContent (aPdf, "invoice.xml"));
    assertEquals ("application/xml", _getEmbeddedFileMimeType (aPdf, "invoice.xml"));
    assertTrue (_hasEmbeddedFile (aPdf, "other.bin"));
    _assertPdfA (aPdf);
  }

  @Test
  public void testSourceDocumentViaSetter () throws Exception
  {
    // PDF/A-3: box and automatically embedded
    byte [] aPdf = _render (new PhivePdfHelper (Locale.GERMANY).validationSourceDocument (_createSourceDocument ())
                                                               .pdfALevel (EPdfALevel.PDF_A_3B),
                            _createEmptyVRL (),
                            "source-document-pdfa3");
    String sText = _getText (aPdf);
    assertTrue (sText, sText.contains ("Quelldokument"));
    assertTrue (sText, sText.contains ("Dateiname"));
    assertTrue (sText, sText.contains ("Größe"));
    assertFalse (sText, sText.contains ("?"));
    assertTrue (_hasEmbeddedFile (aPdf, "invoice.xml"));
    _assertPdfA (aPdf);

    // PDF/A-3 without file name: embedded with the default name, no file name row
    aPdf = _render (new PhivePdfHelper (Locale.US).validationSourceDocument (ValidationSourceDocument.create (SOURCE_DATA.getBytes (StandardCharsets.UTF_8),
                                                                                                              null,
                                                                                                              "application/xml",
                                                                                                              null))
                                                  .pdfALevel (EPdfALevel.PDF_A_3B),
                    _createEmptyVRL (),
                    "source-document-no-name");
    sText = _getText (aPdf);
    assertTrue (sText, sText.contains ("Source Document"));
    assertFalse (sText, sText.contains ("File Name"));
    assertFalse (sText, sText.contains ("Description"));
    assertTrue (_hasEmbeddedFile (aPdf, PhivePdfHelper.DEFAULT_SOURCE_DOCUMENT_FILE_NAME));
    _assertPdfA (aPdf);

    // PDF/A-2: box only, PDF/A-2 does not allow arbitrary embedded files
    aPdf = _render (new PhivePdfHelper (Locale.US).validationSourceDocument (_createSourceDocument ())
                                                  .pdfALevel (EPdfALevel.PDF_A_2B),
                    _createEmptyVRL (),
                    "source-document-pdfa2");
    assertTrue (_getText (aPdf).contains ("Source Document"));
    assertFalse (_hasEmbeddedFile (aPdf, "invoice.xml"));

    // No PDF/A: box only
    aPdf = _render (new PhivePdfHelper (Locale.US).validationSourceDocument (_createSourceDocument ()),
                    _createEmptyVRL (),
                    "source-document-plain");
    assertTrue (_getText (aPdf).contains ("Source Document"));
    assertFalse (_hasEmbeddedFile (aPdf, "invoice.xml"));

    // No source document: no box
    sText = _getText (_render (new PhivePdfHelper (Locale.US).validationSourceDocument (null),
                               _createEmptyVRL (),
                               "source-document-none"));
    assertFalse (sText, sText.contains ("Source Document"));
  }

  @Test
  public void testSourceDocumentFromStream () throws Exception
  {
    // Streamed once for size and hash, read again only to embed it
    final byte [] aSrc = SOURCE_DATA.getBytes (StandardCharsets.UTF_8);
    final ValidationSourceDocument aDoc = ValidationSourceDocument.create (new ByteArrayInputStreamProvider (aSrc),
                                                                           "streamed.xml",
                                                                           "application/xml",
                                                                           null);
    assertNotNull (aDoc);
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).validationSourceDocument (aDoc)
                                                                .pdfALevel (EPdfALevel.PDF_A_3B),
                                  _createEmptyVRL (),
                                  "source-document-stream");
    final String sText = _getText (aPdf);
    assertTrue (sText, sText.contains ("Size: " + aSrc.length + " bytes"));
    assertTrue (sText, sText.contains (ValidationSourceDocument.getSha256Hex (aSrc)));
    assertArrayEquals (aSrc, _getEmbeddedFileContent (aPdf, "streamed.xml"));
    _assertPdfA (aPdf);
  }

  @Test
  public void testSourceDocumentWithoutContent () throws Exception
  {
    // Only the metadata is known: the section is shown, but nothing is embedded
    final byte [] aSrc = SOURCE_DATA.getBytes (StandardCharsets.UTF_8);
    final ValidationSourceDocument aDoc = new ValidationSourceDocument ("invoice.xml",
                                                                        "application/xml",
                                                                        null,
                                                                        aSrc.length,
                                                                        ValidationSourceDocument.getSha256Hex (aSrc),
                                                                        null);
    final byte [] aPdf = _render (new PhivePdfHelper (Locale.US).validationSourceDocument (aDoc)
                                                                .pdfALevel (EPdfALevel.PDF_A_3B),
                                  _createEmptyVRL (),
                                  "source-document-no-content");
    final String sText = _getText (aPdf);
    assertTrue (sText, sText.contains ("File Name: invoice.xml"));
    assertTrue (sText, sText.contains (ValidationSourceDocument.getSha256Hex (aSrc)));
    assertFalse (_hasEmbeddedFile (aPdf, "invoice.xml"));
    _assertPdfA (aPdf);
  }

  @Test
  public void testSourceDocumentReplaced ()
  {
    final ValidationSourceDocument aOther = ValidationSourceDocument.create (new byte [] { 1 },
                                                                             "o.xml",
                                                                             "application/xml",
                                                                             null);
    assertEquals (aOther,
                  new PhivePdfHelper (Locale.US).validationSourceDocument (_createSourceDocument ())
                                                .validationSourceDocument (aOther)
                                                .getValidationSourceDocument ());
  }

  @Test
  public void testSubclassStyling () throws Exception
  {
    final PhivePdfHelper aHelper = new PhivePdfHelper (Locale.US)
    {
      @Override
      protected PLColor getColor (@NonNull final EPhivePdfColor eColor)
      {
        if (eColor == EPhivePdfColor.BG_FAILURE)
          return PLColor.PINK;
        return super.getColor (eColor);
      }
    };
    final byte [] aPdf = _render (aHelper.ves (_createVES (false)), _createVRLWithErrors (true), "subclass");
    final String sText = _getText (aPdf);
    assertTrue (sText, sText.contains ("ERR-001"));
  }
}
