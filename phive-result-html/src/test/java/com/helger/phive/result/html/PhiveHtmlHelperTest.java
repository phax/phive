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
package com.helger.phive.result.html;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.Locale;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.base.location.SimpleLocation;
import com.helger.datetime.helper.PDTFactory;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.diver.api.version.DVRVersionException;
import com.helger.io.file.SimpleFileIO;
import com.helger.io.resource.ClassPathResource;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.artefact.ValidationArtefact;
import com.helger.phive.api.executorset.ValidationExecutorSet;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatus;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.result.ValidationSourceDocument;
import com.helger.phive.api.result.label.EPhiveResultLabel;
import com.helger.phive.api.validity.EExtendedValidity;
import com.helger.xml.microdom.IMicroElement;
import com.helger.xml.microdom.MicroElement;
import com.helger.xml.microdom.serialize.MicroWriter;
import com.helger.xml.serialize.write.EXMLSerializeIndent;
import com.helger.xml.serialize.write.XMLWriterSettings;

/**
 * Test class for class {@link PhiveHtmlHelper}.
 *
 * @author Philip Helger
 */
public final class PhiveHtmlHelperTest
{
  @NonNull
  private static ValidationResultList _createEmptyVRL ()
  {
    return ValidationResultList.createNoSource ().setValidationDuration (Duration.ofMillis (78));
  }

  @Test
  public void testGeneratorMeta () throws DVRVersionException
  {
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");
    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "My Test VES",
                                                                         ValidationExecutorSetStatus.createValidNow ());
    final String sHtml = new PhiveHtmlHelper (Locale.US).ves (aVES).createHtml (_createEmptyVRL ());
    assertTrue (sHtml, sHtml.contains ("name=\"generator\""));
    assertTrue (sHtml, sHtml.contains ("content=\"phive v"));
    assertFalse (sHtml, sHtml.contains ("<meta generator="));
  }

  @Test
  public void testEmptyResultList () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final OffsetDateTime aNow = PDTFactory.getCurrentOffsetDateTimeMillisOnly ();
    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "My Test VES",
                                                                         ValidationExecutorSetStatus.createValidAt (aNow));

    final IMicroElement eBody = new MicroElement ("body");
    new PhiveHtmlHelper (aDisplayLocale).ves (aVES).applyTo (eBody, _createEmptyVRL ());

    final String sHtml = MicroWriter.getNodeAsString (eBody,
                                                      new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertNotNull (sHtml);

    // Check CSS classes present
    assertTrue (sHtml.contains ("class=\"" + CPhiveHtmlCss.CSS_RESULTS + "\""));
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_SUMMARY));
    // No result at all is unclear
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_SUMMARY_UNCLEAR));
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_VES));

    // Check labels
    assertTrue (sHtml.contains ("Validation Result"));
    assertTrue (sHtml.contains ("group:art:1"));
    assertTrue (sHtml.contains ("My Test VES"));
    assertTrue (sHtml.contains ("Success"));

    // Check creation timestamp
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_VALIDATED_AT));
    assertTrue (sHtml.contains ("Validated at"));

    // Check footer with phive link
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_FOOTER));
    assertTrue (sHtml.contains ("href=\"https://github.com/phax/phive\""));
    assertTrue (sHtml.contains (">phive<"));
  }

  @Test
  public void testWithErrors () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "2.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "Test VES with errors",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    // Create a validation result with errors
    final ValidationArtefact aVA = new ValidationArtefact (EValidationType.XSD,
                                                           new ClassPathResource ("test/dummy.xsd"));
    final ErrorList aErrorList = new ErrorList ();
    aErrorList.add (SingleError.builderError ()
                               .errorID ("ERR-001")
                               .errorFieldName ("/invoice/id")
                               .errorText ("Value is missing")
                               .errorLocation (new SimpleLocation ("test.xml", 10, 5))
                               .build ());
    aErrorList.add (SingleError.builderWarn ().errorID ("WARN-001").errorText ("Deprecated element used").build ());
    final ValidationResult aVR = new ValidationResult (aVA,
                                                       aErrorList,
                                                       EExtendedValidity.INVALID,
                                                       Duration.ofMillis (42));

    final ValidationResultList aVRL = _createEmptyVRL ();
    aVRL.add (aVR);
    assertSame (EExtendedValidity.INVALID, aVRL.getOverallValidity ());

    final IMicroElement eBody = new MicroElement ("body");
    new PhiveHtmlHelper (aDisplayLocale).ves (aVES).applyTo (eBody, aVRL);

    final String sHtml = MicroWriter.getNodeAsString (eBody,
                                                      new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertNotNull (sHtml);

    // Check failure indicated
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_SUMMARY_FAILURE));
    assertFalse (sHtml.contains (CPhiveHtmlCss.CSS_SUMMARY_SUCCESS));

    // Check error items present
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_ITEMS));
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_ITEM_ERROR));
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_ITEM_WARNING));

    // Check error content
    assertTrue (sHtml.contains ("ERR-001"));
    assertTrue (sHtml.contains ("Value is missing"));
    assertTrue (sHtml.contains ("/invoice/id"));
    assertTrue (sHtml.contains ("test.xml:10:5"));
    assertTrue (sHtml.contains ("WARN-001"));
    assertTrue (sHtml.contains ("Deprecated element used"));

    // Check artifact info
    assertTrue (sHtml.contains ("xsd"));
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_RESULT_FAILURE));
  }

  @Test
  public void testWithSkippedLayer () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "3.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "Test with skip",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    // Create a skipped result
    final ValidationArtefact aVA = new ValidationArtefact (EValidationType.XSD,
                                                           new ClassPathResource ("test/dummy.xsd"));
    final ValidationResult aVR = ValidationResult.createSkippedResult (aVA);

    final ValidationResultList aVRL = _createEmptyVRL ();
    aVRL.add (aVR);

    final IMicroElement eBody = new MicroElement ("body");
    new PhiveHtmlHelper (aDisplayLocale).ves (aVES).applyTo (eBody, aVRL);

    final String sHtml = MicroWriter.getNodeAsString (eBody,
                                                      new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertNotNull (sHtml);

    // Check skipped indicated
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_RESULT_SKIPPED));
    assertTrue (sHtml.contains ("Skipped"));
  }

  @Test
  public void testWithoutVES ()
  {
    final Locale aDisplayLocale = Locale.US;

    final IMicroElement eBody = new MicroElement ("body");
    new PhiveHtmlHelper (aDisplayLocale).ves (null).applyTo (eBody, _createEmptyVRL ());

    final String sHtml = MicroWriter.getNodeAsString (eBody,
                                                      new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertNotNull (sHtml);

    // No VES section
    assertFalse (sHtml.contains (CPhiveHtmlCss.CSS_VES));
    // But summary still present
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_SUMMARY));
  }

  @Test
  public void testCreateFullPage () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "Page Test",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final String sHtml = new PhiveHtmlHelper (aDisplayLocale).ves (aVES).createHtml (_createEmptyVRL ());
    assertNotNull (sHtml);

    // Check full page structure
    assertTrue (sHtml.contains ("<html"));
    assertTrue (sHtml.contains ("<head>"));
    assertTrue (sHtml.contains ("<meta charset=\"UTF-8\""));
    assertTrue (sHtml.contains ("<title>Validation Result</title>"));
    assertTrue (sHtml.contains ("<body>"));
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_RESULTS));
  }

  @Test
  public void testCssInlineInjection () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "CSS Test",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final String sCustomCss = ".phive-results { background: #fff; } .phive-item-error { color: red; }";
    final String sHtml = new PhiveHtmlHelper (aDisplayLocale).ves (aVES)
                                                             .addCssInline (sCustomCss)
                                                             .createHtml (_createEmptyVRL ());
    assertTrue (sHtml.contains ("<style>" + sCustomCss + "</style>"));
  }

  @Test
  public void testCssLinkInjection () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "CSS Link Test",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final String sCssUrl = "https://example.com/phive-styles.css";
    final String sHtml = new PhiveHtmlHelper (aDisplayLocale).ves (aVES)
                                                             .addCssLink (sCssUrl)
                                                             .createHtml (_createEmptyVRL ());
    assertTrue (sHtml.contains ("rel=\"stylesheet\""));
    assertTrue (sHtml.contains ("href=\"" + sCssUrl + "\""));
  }

  @Test
  public void testMultipleCssInjections () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "Multi CSS Test",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final String sHtml = new PhiveHtmlHelper (aDisplayLocale).ves (aVES)
                                                             .addCssLink ("https://example.com/a.css")
                                                             .addCssLink ("https://example.com/b.css")
                                                             .addCssInline ("body { margin: 0; }")
                                                             .addCssInline ("h1 { color: blue; }")
                                                             .createHtml (_createEmptyVRL ());
    assertTrue (sHtml.contains ("href=\"https://example.com/a.css\""));
    assertTrue (sHtml.contains ("href=\"https://example.com/b.css\""));
    assertTrue (sHtml.contains ("body { margin: 0; }"));
    assertTrue (sHtml.contains ("h1 { color: blue; }"));
  }

  @Test
  public void testCustomLabels () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.GERMAN;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "Label Test",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final IMicroElement eBody = new MicroElement ("body");
    new PhiveHtmlHelper (aDisplayLocale).ves (aVES)
                                        .label (EPhiveResultLabel.VALIDATION_RESULT, "ValRes1")
                                        .label (EPhiveResultLabel.OVERALL_RESULT, "OverallRes1")
                                        .label (EPhiveResultLabel.SEVERITY_SUCCESS, "Success1")
                                        .applyTo (eBody, _createEmptyVRL ());

    final String sHtml = MicroWriter.getNodeAsString (eBody,
                                                      new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertTrue (sHtml.contains ("ValRes1"));
    assertTrue (sHtml.contains ("OverallRes1"));
    assertTrue (sHtml.contains ("Success1"));
  }

  @Test
  public void testErrorTestExtractor () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "Test Extractor",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final ValidationArtefact aVA = new ValidationArtefact (EValidationType.XSD,
                                                           new ClassPathResource ("test/dummy.xsd"));
    final ErrorList aErrorList = new ErrorList ();
    aErrorList.add (SingleError.builderError ()
                               .errorID ("SCH-01")
                               .errorText ("Rule violated")
                               .errorLocation (new SimpleLocation ("doc.xml", 5, 10))
                               .build ());
    final ValidationResult aVR = new ValidationResult (aVA,
                                                       aErrorList,
                                                       EExtendedValidity.INVALID,
                                                       Duration.ofMillis (30));
    final ValidationResultList aVRL = _createEmptyVRL ();
    aVRL.add (aVR);

    final IMicroElement eBody = new MicroElement ("body");
    new PhiveHtmlHelper (aDisplayLocale).ves (aVES)
                                        .errorTestExtractor ((err, loc) -> "//invoice/id != ''")
                                        .applyTo (eBody, aVRL);

    final String sHtml = MicroWriter.getNodeAsString (eBody,
                                                      new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    // Test column header and value present
    assertTrue (sHtml.contains (">Test<"));
    assertTrue (sHtml.contains ("//invoice/id != ''"));
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_ERROR_TEST));
  }

  @Test
  public void testSourceData () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "Source Data Test",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final String sSourceData = "<invoice>\n" + "  <id>123</id>\n" + "  <total>100.00</total>\n" + "</invoice>";
    final IMicroElement eBody = new MicroElement ("body");
    new PhiveHtmlHelper (aDisplayLocale).ves (aVES).sourceData (sSourceData).applyTo (eBody, _createEmptyVRL ());

    final String sHtml = MicroWriter.getNodeAsString (eBody,
                                                      new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));

    // Check source section present
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_SOURCE));
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_SOURCE_TABLE));
    assertTrue (sHtml.contains ("Source Data"));

    // Check line anchors
    assertTrue (sHtml.contains ("id=\"L1\""));
    assertTrue (sHtml.contains ("id=\"L2\""));
    assertTrue (sHtml.contains ("id=\"L3\""));
    assertTrue (sHtml.contains ("id=\"L4\""));
    assertTrue (sHtml.contains ("href=\"#L1\""));

    // Check line numbers
    assertTrue (sHtml.contains (">1<"));
    assertTrue (sHtml.contains (">4<"));

    // Check content is present (XML-escaped)
    assertTrue (sHtml.contains ("&lt;invoice&gt;"));
    assertTrue (sHtml.contains ("&lt;id&gt;123&lt;/id&gt;"));

    // Check CSS classes on cells
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_SOURCE_LINE_NUMBER));
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_SOURCE_LINE_CONTENT));
  }

  @Test
  public void testSourceDocument ()
  {
    final byte [] aContent = "<invoice/>".getBytes (StandardCharsets.UTF_8);
    final IMicroElement eBody = new MicroElement ("body");
    new PhiveHtmlHelper (Locale.US).validationSourceDocument (ValidationSourceDocument.create (aContent,
                                                                                               "invoice.xml",
                                                                                               "application/xml",
                                                                                               "My invoice"))
                                   .applyTo (eBody, _createEmptyVRL ());
    final String sHtml = MicroWriter.getNodeAsString (eBody,
                                                      new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertTrue (sHtml, sHtml.contains (CPhiveHtmlCss.CSS_SOURCE_DOCUMENT));
    assertTrue (sHtml, sHtml.contains ("Source Document"));
    assertTrue (sHtml, sHtml.contains ("invoice.xml"));
    assertTrue (sHtml, sHtml.contains ("My invoice"));
    assertTrue (sHtml, sHtml.contains ("10 bytes"));
    assertTrue (sHtml, sHtml.contains (ValidationSourceDocument.getSha256Hex (aContent)));
    assertTrue (sHtml, sHtml.indexOf (CPhiveHtmlCss.CSS_SOURCE_DOCUMENT) < sHtml.indexOf (CPhiveHtmlCss.CSS_SUMMARY));

    // Without file name and description
    final IMicroElement eBody2 = new MicroElement ("body");
    new PhiveHtmlHelper (Locale.US).validationSourceDocument (ValidationSourceDocument.create (aContent,
                                                                                               null,
                                                                                               "application/xml",
                                                                                               null))
                                   .applyTo (eBody2, _createEmptyVRL ());
    final String sHtml2 = MicroWriter.getNodeAsString (eBody2, new XMLWriterSettings ());
    assertFalse (sHtml2, sHtml2.contains ("File Name"));
    assertFalse (sHtml2, sHtml2.contains ("Description"));
    assertTrue (sHtml2, sHtml2.contains ("SHA-256"));
  }

  @Test
  public void testSourceDataNotPresentWhenNull () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "No Source Test",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final IMicroElement eBody = new MicroElement ("body");
    new PhiveHtmlHelper (aDisplayLocale).ves (aVES).applyTo (eBody, _createEmptyVRL ());

    final String sHtml = MicroWriter.getNodeAsString (eBody,
                                                      new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertFalse (sHtml.contains (CPhiveHtmlCss.CSS_SOURCE));
  }

  @Test
  public void testDefaultStylesheet () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "Stylesheet Test",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final String sHtml = new PhiveHtmlHelper (aDisplayLocale).ves (aVES)
                                                             .useDefaultCSS ()
                                                             .createHtml (_createEmptyVRL ());
    // Default stylesheet should be present as inline style
    assertTrue (sHtml.contains ("<style>"));
    assertTrue (sHtml.contains (".phive-results"));
    assertTrue (sHtml.contains (".phive-summary-success"));
    assertTrue (sHtml.contains (".phive-summary-failure"));
    assertTrue (sHtml.contains (".phive-item-error"));
    assertTrue (sHtml.contains (".phive-source-table"));
  }

  @Test
  public void testDefaultStylesheetNotPresentByDefault () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "No Style Test",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final String sHtml = new PhiveHtmlHelper (aDisplayLocale).ves (aVES).createHtml (_createEmptyVRL ());
    // No <style> element should be present
    assertFalse (sHtml.contains ("<style>"));
  }

  @Test
  public void testHtmlDocumentWithLang () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.FRENCH;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "Lang Test",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final String sHtml = new PhiveHtmlHelper (aDisplayLocale).ves (aVES).createHtml (_createEmptyVRL ());
    assertTrue (sHtml.contains ("lang=\"fr\""));
  }

  @Test
  public void testCreatePageWithSuccess () throws DVRVersionException
  {
    final Locale aDisplayLocale = Locale.US;
    final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

    final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                         "Test Extractor",
                                                                         ValidationExecutorSetStatus.createValidNow ());

    final ValidationArtefact aVA = new ValidationArtefact (EValidationType.XSD,
                                                           new ClassPathResource ("test/dummy.xsd"));
    final ErrorList aErrorList = new ErrorList ();
    final ValidationResult aVR = new ValidationResult (aVA,
                                                       aErrorList,
                                                       EExtendedValidity.VALID,
                                                       Duration.ofMillis (30));
    final ValidationResultList aVRL = _createEmptyVRL ();
    aVRL.add (aVR);

    final String sSourceData = """
        <?xml version="1.0" encoding="UTF-8"?>
        <!-- This example demonstrates an invoice in Australia that has additional freight charges included at the document level of the invoice -->
        <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2" xmlns:cac="urn:oasis:names:specification:ubl:schema:xsd:CommonAggregateComponents-2" xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
            <cbc:CustomizationID>urn:peppol:pint:billing-1@aunz-1</cbc:CustomizationID>
            <cbc:ProfileID>urn:peppol:bis:billing</cbc:ProfileID>
            <cbc:ID>12345554</cbc:ID>
            <cbc:IssueDate>2021-09-10</cbc:IssueDate>
            <cbc:DueDate>2021-10-30</cbc:DueDate>
            <cbc:InvoiceTypeCode>380</cbc:InvoiceTypeCode>
            <cbc:Note>Freight Terms</cbc:Note>
            <cbc:DocumentCurrencyCode>AUD</cbc:DocumentCurrencyCode>
            <cbc:AccountingCost>4025:123:4343</cbc:AccountingCost>
            <cbc:BuyerReference>Your reference 123</cbc:BuyerReference>
               <cac:OrderReference>
               <cbc:ID>PurchaseOrderReference</cbc:ID>
            </cac:OrderReference>
        </Invoice>""";

    final String sHtml = new PhiveHtmlHelper (aDisplayLocale).ves (aVES)
                                                             .sourceData (sSourceData)
                                                             .useDefaultCSS ()
                                                             // .addCssInline (".phive-source-table
                                                             // { font-size: 20pt !important;}")
                                                             .createHtml (aVRL,
                                                                          new XMLWriterSettings ().setIndent (EXMLSerializeIndent.INDENT_AND_ALIGN));

    assertNotNull (sHtml);

    SimpleFileIO.writeFile (new File ("target/test-report-success1.html"), sHtml.getBytes (StandardCharsets.UTF_8));
  }

  @Test
  public void testCreatePageWithError () throws DVRVersionException
  {
    int nIndex = 1;
    for (final Locale aDisplayLocale : new Locale [] { Locale.US, Locale.GERMANY, Locale.FRANCE })
    {
      final DVRCoordinate aVESID = DVRCoordinate.create ("group", "art", "1.0");

      final ValidationExecutorSet <?> aVES = new ValidationExecutorSet <> (aVESID,
                                                                           "Test Extractor",
                                                                           ValidationExecutorSetStatus.createValidNow ());

      final ValidationArtefact aVA = new ValidationArtefact (EValidationType.XSD,
                                                             new ClassPathResource ("test/dummy.xsd"));
      final ErrorList aErrorList = new ErrorList ();
      aErrorList.add (SingleError.builderError ()
                                 .errorID ("SCH-01")
                                 .errorText ("[SAX] cvc-complex-type.2.4.b: Content des Elements 'rsm:ExchangedDo\n" +
                                             "\"urn:un:unece:uncefact:data:standard:ReusableAggregateBusinessinfol\n" +
                                             "\"urn:un:unece: uncefact: data standard:ReusableAggregateBusinessinforn\n" +
                                             "\"urn:un:unece:uncefact:data:standard:ReusableAggregateBusinessinforr\n" +
                                             "wird erwartet.")
                                 .errorLocation (new SimpleLocation ("file:///C:/data/anywhere/GitHub/nexus-e-invoice-inbound/target/azure-functions/nexus-e-invoice-inbound-1764342750985/string-22755--1337810674",
                                                                     1,
                                                                     1191))
                                 .build ());
      final ValidationResult aVR = new ValidationResult (aVA,
                                                         aErrorList,
                                                         EExtendedValidity.INVALID,
                                                         Duration.ofMillis (4321));
      final ValidationResultList aVRL = _createEmptyVRL ();
      aVRL.add (aVR);

      final String sSourceData = "<invoice>\n" + "  <id>123</id>\n" + "  <total>100.00</total>\n" + "</invoice>";

      final String sHtml = new PhiveHtmlHelper (aDisplayLocale).ves (aVES)
                                                               .sourceData (sSourceData)
                                                               .useDefaultCSS ()
                                                               .createHtml (aVRL,
                                                                            new XMLWriterSettings ().setIndent (EXMLSerializeIndent.INDENT_AND_ALIGN));
      assertNotNull (sHtml);

      SimpleFileIO.writeFile (new File ("target/test-report-error" + nIndex + ".html"),
                              sHtml.getBytes (StandardCharsets.UTF_8));
      ++nIndex;
    }
  }

  @Test
  public void testVendorAndFooter ()
  {
    final IMicroElement eBody = new MicroElement ("body");
    new PhiveHtmlHelper (Locale.US).vendor ("ACME Validator", "https://acme.example.org")
                                   .showFooter (false)
                                   .applyTo (eBody, _createEmptyVRL ());
    String sHtml = MicroWriter.getNodeAsString (eBody, new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_VALIDATED_BY));
    assertTrue (sHtml.contains ("Validated by"));
    assertTrue (sHtml.contains ("href=\"https://acme.example.org\""));
    assertTrue (sHtml.contains (">ACME Validator<"));
    assertFalse (sHtml.contains (CPhiveHtmlCss.CSS_FOOTER));

    // Vendor without URL and with footer
    final IMicroElement eBody2 = new MicroElement ("body");
    new PhiveHtmlHelper (Locale.GERMANY).vendor ("ACME Validator", null).applyTo (eBody2, _createEmptyVRL ());
    sHtml = MicroWriter.getNodeAsString (eBody2, new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertTrue (sHtml.contains ("Validiert durch"));
    assertTrue (sHtml.contains (">ACME Validator<"));
    assertFalse (sHtml.contains ("acme.example.org"));
    assertTrue (sHtml.contains (CPhiveHtmlCss.CSS_FOOTER));
  }

  @Test
  public void testLocationColumnOnlyIfPresent ()
  {
    final ValidationArtefact aVA = new ValidationArtefact (EValidationType.XSD,
                                                           new ClassPathResource ("test/dummy.xsd"));
    final ErrorList aErrorList = new ErrorList ();
    aErrorList.add (SingleError.builderError ().errorID ("ERR-001").errorText ("Value is missing").build ());
    aErrorList.add (SingleError.builderWarn ().errorID ("WARN-001").errorText ("Deprecated element used").build ());
    final ValidationResultList aVRL = _createEmptyVRL ();
    aVRL.add (new ValidationResult (aVA, aErrorList, EExtendedValidity.INVALID, Duration.ofMillis (42)));

    IMicroElement eBody = new MicroElement ("body");
    new PhiveHtmlHelper (Locale.US).applyTo (eBody, aVRL);
    String sHtml = MicroWriter.getNodeAsString (eBody, new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertTrue (sHtml.contains ("ERR-001"));
    assertFalse (sHtml.contains (">Location<"));
    assertFalse (sHtml.contains (CPhiveHtmlCss.CSS_ERROR_LOCATION));

    // Only one item with a location is enough to show the column
    aErrorList.add (SingleError.builderWarn ()
                               .errorID ("WARN-002")
                               .errorText ("Other")
                               .errorLocation (new SimpleLocation ("test.xml", 10, 5))
                               .build ());
    final ValidationResultList aVRL2 = _createEmptyVRL ();
    aVRL2.add (new ValidationResult (aVA, aErrorList, EExtendedValidity.INVALID, Duration.ofMillis (42)));
    eBody = new MicroElement ("body");
    new PhiveHtmlHelper (Locale.US).applyTo (eBody, aVRL2);
    sHtml = MicroWriter.getNodeAsString (eBody, new XMLWriterSettings ().setIndent (EXMLSerializeIndent.NONE));
    assertTrue (sHtml.contains (">Location<"));
    assertTrue (sHtml.contains ("test.xml:10:5"));
  }
}
