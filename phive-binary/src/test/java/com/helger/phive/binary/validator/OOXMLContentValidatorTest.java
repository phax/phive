/*
 * Copyright (C) 2024-2026 Philip Helger (www.helger.com)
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
package com.helger.phive.binary.validator;

import static com.helger.phive.binary.mock.MockBinaryContent.createDocx;
import static com.helger.phive.binary.mock.MockBinaryContent.createXlsx;
import static com.helger.phive.binary.mock.MockBinaryContent.createZip;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import com.helger.io.resource.inmemory.ReadableResourceByteArray;
import com.helger.io.zip.ZipWalkerSettings;

/**
 * Test class for class {@link OOXMLContentValidator}.
 *
 * @author Philip Helger
 */
public final class OOXMLContentValidatorTest
{
  private static final OOXMLContentValidator XLSX = new OOXMLContentValidator (OOXMLContentValidator.CONTENT_TYPE_SPREADSHEETML_WORKBOOK);

  @Test
  public void testContentTypes ()
  {
    final String sCT = OOXMLContentValidator.CONTENT_TYPE_SPREADSHEETML_WORKBOOK;
    // Single quoted attributes and a Default instead of an Override
    assertTrue (XLSX.isValidContent (createZip ("[Content_Types].xml",
                                                "<Types xmlns='" +
                                                                       OOXMLContentValidator.NS_CONTENT_TYPES +
                                                                       "'><Default Extension='bin' ContentType='" +
                                                                       sCT +
                                                                       "'/></Types>")));
    // The content type only as text, not as attribute
    assertFalse (XLSX.isValidContent (createZip ("[Content_Types].xml",
                                                 "<Types xmlns='" +
                                                                        OOXMLContentValidator.NS_CONTENT_TYPES +
                                                                        "'><!-- " +
                                                                        sCT +
                                                                        " --></Types>")));
    // Wrong namespace
    assertFalse (XLSX.isValidContent (createZip ("[Content_Types].xml",
                                                 "<Types xmlns='urn:other'><Default Extension='bin' ContentType='" +
                                                                        sCT +
                                                                        "'/></Types>")));
    // Not well-formed
    assertFalse (XLSX.isValidContent (createZip ("[Content_Types].xml", "<Types")));
    // Content types part in a sub directory
    assertFalse (XLSX.isValidContent (createZip ("x/[Content_Types].xml",
                                                 "<Types xmlns='" +
                                                                          OOXMLContentValidator.NS_CONTENT_TYPES +
                                                                          "'><Default Extension='bin' ContentType='" +
                                                                          sCT +
                                                                          "'/></Types>")));
  }

  @Test
  public void testZipLimits ()
  {
    // The content types part is the first entry; a second, big entry follows
    final byte [] aBig = createZip ("readme.txt", "x".repeat (100_000), "[Content_Types].xml", "<x/>");
    final OOXMLContentValidator aLimited = new OOXMLContentValidator (OOXMLContentValidator.CONTENT_TYPE_SPREADSHEETML_WORKBOOK,
                                                                      new ZipWalkerSettings ().setMaxTotalUncompressedBytes (1000));
    assertFalse (aLimited.isValidContent (aBig));
    // The limits are only applied up to the content types part - the walk stops there
    assertTrue (aLimited.isValidContent (createXlsx ()));
  }

  @Test
  public void testStream ()
  {
    assertTrue (XLSX.isValidContent (new ReadableResourceByteArray (createXlsx ())));
    assertFalse (XLSX.isValidContent (new ReadableResourceByteArray (createDocx ())));
    assertFalse (XLSX.isValidContent (new ReadableResourceByteArray (new byte [0])));
  }
}
