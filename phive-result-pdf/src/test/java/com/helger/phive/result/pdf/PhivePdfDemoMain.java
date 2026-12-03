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

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;

import org.jspecify.annotations.NonNull;

import com.helger.base.location.SimpleLocation;
import com.helger.diagnostics.error.SingleError;
import com.helger.diagnostics.error.list.ErrorList;
import com.helger.diver.api.coord.DVRCoordinate;
import com.helger.io.resource.ClassPathResource;
import com.helger.pdflayout.pdfa.EPdfALevel;
import com.helger.phive.api.EValidationType;
import com.helger.phive.api.artefact.ValidationArtefact;
import com.helger.phive.api.executorset.ValidationExecutorSet;
import com.helger.phive.api.executorset.status.ValidationExecutorSetStatus;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.result.ValidationSourceDocument;
import com.helger.phive.api.validity.EExtendedValidity;

/**
 * Not a test: creates a PDF report for a successful and for a failed validation in
 * <code>target/pdf-demo</code> to look at the layout. Run the <code>main</code> method from the IDE
 * with the module directory as working directory.
 *
 * @author Philip Helger
 */
public final class PhivePdfDemoMain
{
  private static final String SOURCE_DATA = """
      <?xml version="1.0" encoding="UTF-8"?>
      <Invoice xmlns="urn:oasis:names:specification:ubl:schema:xsd:Invoice-2"
               xmlns:cbc="urn:oasis:names:specification:ubl:schema:xsd:CommonBasicComponents-2">
        <cbc:ID>INV-4711</cbc:ID>
        <cbc:IssueDate>2026-12-03</cbc:IssueDate>
        <cbc:DocumentCurrencyCode>EUR</cbc:DocumentCurrencyCode>
        <cbc:Note>Grüße aus Wien</cbc:Note>
      </Invoice>""";

  private PhivePdfDemoMain ()
  {}

  @NonNull
  private static ValidationResultList _createVRL (final boolean bSuccess)
  {
    final ErrorList aSchematronErrors = new ErrorList ();
    if (!bSuccess)
    {
      aSchematronErrors.add (SingleError.builderError ()
                                        .errorID ("BR-02")
                                        .errorFieldName ("/Invoice")
                                        .errorText ("An Invoice shall have an Invoice number (BT-1).")
                                        .errorLocation (new SimpleLocation ("invoice.xml", 2, 1))
                                        .build ());
      aSchematronErrors.add (SingleError.builderError ()
                                        .errorID ("BR-CO-15")
                                        .errorFieldName ("/Invoice/cac:LegalMonetaryTotal")
                                        .errorText ("Invoice total amount with VAT (BT-112) = Invoice total amount without VAT (BT-109) + Invoice total VAT amount (BT-110).")
                                        .build ());
    }
    aSchematronErrors.add (SingleError.builderWarn ()
                                      .errorID ("PEPPOL-EN16931-R003")
                                      .errorFieldName ("/Invoice")
                                      .errorText ("A buyer reference or purchase order reference MUST be provided.")
                                      .build ());

    final ValidationResultList ret = ValidationResultList.createNoSource ().setValidationDuration (Duration.ofMillis (123));
    ret.add (new ValidationResult (new ValidationArtefact (EValidationType.XSD,
                                                           new ClassPathResource ("schemas/UBL-Invoice-2.1.xsd")),
                                   new ErrorList (),
                                   EExtendedValidity.VALID,
                                   Duration.ofMillis (21)));
    ret.add (new ValidationResult (new ValidationArtefact (EValidationType.SCHEMATRON_XSLT2,
                                                           new ClassPathResource ("schematron/CEN-EN16931-UBL.xslt")),
                                   aSchematronErrors,
                                   bSuccess ? EExtendedValidity.VALID : EExtendedValidity.INVALID,
                                   Duration.ofMillis (102)));
    return ret;
  }

  private static void _createPdf (final boolean bSuccess, @NonNull final File aFile) throws Exception
  {
    new PhivePdfHelper (Locale.US).ves (new ValidationExecutorSet <> (DVRCoordinate.create ("eu.peppol.bis3",
                                                                                            "invoice",
                                                                                            "2026.5"),
                                                                      "Peppol BIS Billing UBL Invoice",
                                                                      ValidationExecutorSetStatus.createValidNow ()))
                                  .vendor ("ACME Validator", "https://acme.example.org")
                                  .errorTestExtractor ((aError, aLocale) -> "exists(cbc:ID)")
                                  .pdfALevel (EPdfALevel.PDF_A_3A)
                                  .pdfUA (true)
                                  .validationSourceDocument (new ValidationSourceDocument (SOURCE_DATA.getBytes (StandardCharsets.UTF_8),
                                                                                           "invoice.xml",
                                                                                           "The validated invoice"))
                                  .sourceData (SOURCE_DATA)
                                  .createPdf (_createVRL (bSuccess), aFile);
  }

  public static void main (final String [] args) throws Exception
  {
    final File aDir = new File ("target/pdf-demo");
    aDir.mkdirs ();
    final File aSuccess = new File (aDir, "demo-success.pdf");
    final File aFailure = new File (aDir, "demo-failure.pdf");
    _createPdf (true, aSuccess);
    _createPdf (false, aFailure);
    System.out.println ("Created " + aSuccess.getAbsolutePath ());
    System.out.println ("Created " + aFailure.getAbsolutePath ());
  }
}
