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
package com.helger.phive.binary.impl;

import static com.helger.phive.binary.mock.MockBinaryContent.ascii;
import static com.helger.phive.binary.mock.MockBinaryContent.bytes;
import static com.helger.phive.binary.mock.MockBinaryContent.createCompoundFile;
import static com.helger.phive.binary.mock.MockBinaryContent.createDocx;
import static com.helger.phive.binary.mock.MockBinaryContent.createImage;
import static com.helger.phive.binary.mock.MockBinaryContent.createXlsx;
import static com.helger.phive.binary.mock.MockBinaryContent.createZip;
import static com.helger.phive.binary.mock.MockBinaryContent.truncate;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.nio.charset.StandardCharsets;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.phive.binary.EPhiveContentValidationMode;
import com.helger.phive.binary.FileFormatRegistry;
import com.helger.phive.binary.IFileFormatDescriptor;
import com.helger.phive.binary.IPhiveContentValidator;

/**
 * Test the content validators of all predefined file format descriptors with valid and invalid
 * content, for both validation modes.
 *
 * @author Philip Helger
 */
public final class FileFormatDescriptorContentValidatorTest
{
  @NonNull
  private static IFileFormatDescriptor _get (@NonNull final String sFileExt)
  {
    final IFileFormatDescriptor ret = FileFormatRegistry.getInstance ()
                                                        .getFileFormatDescriptorByFileExtension (sFileExt);
    assertNotNull (sFileExt, ret);
    return ret;
  }

  @NonNull
  private static IPhiveContentValidator _leading (@NonNull final String sFileExt)
  {
    final IPhiveContentValidator ret = _get (sFileExt).findContentValidator (EPhiveContentValidationMode.LEADING_BYTES);
    assertNotNull (sFileExt, ret);
    // Speed prefers the leading bytes
    assertSame (ret, _get (sFileExt).getContentValidatorFavourSpeed ());
    return ret;
  }

  @NonNull
  private static IPhiveContentValidator _full (@NonNull final String sFileExt)
  {
    final IPhiveContentValidator ret = _get (sFileExt).findContentValidator (EPhiveContentValidationMode.FULL_PARSE);
    assertNotNull (sFileExt, ret);
    // Accuracy prefers the full parse
    assertSame (ret, _get (sFileExt).getContentValidatorFavourAccuracy ());
    return ret;
  }

  private static void _assertNoFullParse (@NonNull final String sFileExt)
  {
    final IFileFormatDescriptor aDesc = _get (sFileExt);
    assertNull (sFileExt, aDesc.findContentValidator (EPhiveContentValidationMode.FULL_PARSE));
    // Accuracy falls back to the leading bytes
    assertSame (aDesc.findContentValidator (EPhiveContentValidationMode.LEADING_BYTES),
                aDesc.getContentValidatorFavourAccuracy ());
  }

  @Test
  public void testCSV ()
  {
    // CSV has no content validator - any text could be CSV
    final IFileFormatDescriptor aCSV = _get ("csv");
    assertTrue (aCSV.getAllContentValidators ().isEmpty ());
    assertNull (aCSV.getContentValidatorFavourSpeed ());
    assertNull (aCSV.getContentValidatorFavourAccuracy ());
  }

  @Test
  public void testDOCX ()
  {
    final IPhiveContentValidator aLeading = _leading ("docx");
    final IPhiveContentValidator aFull = _full ("docx");
    // Leading bytes: any ZIP
    assertTrue (aLeading.isValidContent (createDocx ()));
    assertTrue (aLeading.isValidContent (createXlsx ()));
    assertFalse (aLeading.isValidContent (ascii ("%PDF-1.7")));
    // Full parse: only a WordprocessingML package
    assertTrue (aFull.isValidContent (createDocx ()));
    assertFalse (aFull.isValidContent (createXlsx ()));
    assertFalse (aFull.isValidContent (createZip ("readme.txt", "Hello")));
    assertFalse (aFull.isValidContent (truncate (createDocx ())));
  }

  @Test
  public void testGIF ()
  {
    final IPhiveContentValidator aLeading = _leading ("gif");
    assertTrue (aLeading.isValidContent (ascii ("GIF87a....")));
    assertTrue (aLeading.isValidContent (ascii ("GIF89a....")));
    assertFalse (aLeading.isValidContent (ascii ("GIF88a....")));
    assertFalse (aLeading.isValidContent (ascii ("GIF8")));
    assertFalse (aLeading.isValidContent (new byte [0]));

    final IPhiveContentValidator aFull = _full ("gif");
    final byte [] aGIF = createImage ("gif");
    assertTrue (aLeading.isValidContent (aGIF));
    assertTrue (aFull.isValidContent (aGIF));
    assertFalse (aFull.isValidContent (truncate (aGIF)));
    assertFalse (aFull.isValidContent (ascii ("GIF89a....")));
    assertFalse (aFull.isValidContent (createImage ("png")));
  }

  @Test
  public void testJPG ()
  {
    final IPhiveContentValidator aLeading = _leading ("jpg");
    assertSame (_get ("jpg"), _get ("jpeg"));
    // SOI followed by an APP0 (JFIF) or APP1 (Exif) marker
    assertTrue (aLeading.isValidContent (bytes (0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10)));
    assertTrue (aLeading.isValidContent (bytes (0xff, 0xd8, 0xff, 0xe1, 0x00, 0x10)));
    // SOI without a following marker
    assertFalse (aLeading.isValidContent (bytes (0xff, 0xd8, 0x00, 0x00)));
    assertFalse (aLeading.isValidContent (bytes (0xff, 0xd8)));
    assertFalse (aLeading.isValidContent (new byte [0]));

    final IPhiveContentValidator aFull = _full ("jpg");
    final byte [] aJPG = createImage ("jpeg");
    assertTrue (aLeading.isValidContent (aJPG));
    assertTrue (aFull.isValidContent (aJPG));
    assertFalse (aFull.isValidContent (truncate (aJPG)));
    assertFalse (aFull.isValidContent (bytes (0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10)));
    assertFalse (aFull.isValidContent (createImage ("png")));
  }

  @Test
  public void testPDF ()
  {
    final IPhiveContentValidator aLeading = _leading ("pdf");
    assertTrue (aLeading.isValidContent (ascii ("%PDF-1.7\n%...")));
    assertFalse (aLeading.isValidContent (ascii ("%PdF-1.7")));
    assertFalse (aLeading.isValidContent (ascii (" %PDF-1.7")));
    assertFalse (aLeading.isValidContent (new byte [0]));
    // Would need a PDF parser
    _assertNoFullParse ("pdf");
  }

  @Test
  public void testPNG ()
  {
    final IPhiveContentValidator aLeading = _leading ("png");
    assertTrue (aLeading.isValidContent (bytes (0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a, 0x00)));
    // Line ending converted by a text transfer
    assertFalse (aLeading.isValidContent (bytes (0x89, 'P', 'N', 'G', 0x0a, 0x1a, 0x0a, 0x00)));
    assertFalse (aLeading.isValidContent (ascii ("PNG")));

    final IPhiveContentValidator aFull = _full ("png");
    final byte [] aPNG = createImage ("png");
    assertTrue (aLeading.isValidContent (aPNG));
    assertTrue (aFull.isValidContent (aPNG));
    assertFalse (aFull.isValidContent (truncate (aPNG)));
    assertFalse (aFull.isValidContent (bytes (0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a, 0x00)));
    assertFalse (aFull.isValidContent (createImage ("gif")));
  }

  @Test
  public void testPSD ()
  {
    final IPhiveContentValidator aLeading = _leading ("psd");
    assertTrue (aLeading.isValidContent (ascii ("8BPS\u0000\u0001")));
    assertFalse (aLeading.isValidContent (ascii ("8BPX")));
    // The JDK has no PSD reader
    _assertNoFullParse ("psd");
  }

  @Test
  public void testTIFF ()
  {
    final IPhiveContentValidator aLeading = _leading ("tif");
    assertSame (_get ("tif"), _get ("tiff"));
    // TIFF, little and big endian
    assertTrue (aLeading.isValidContent (bytes ('I', 'I', 42, 0, 8, 0, 0, 0)));
    assertTrue (aLeading.isValidContent (bytes ('M', 'M', 0, 42, 0, 0, 0, 8)));
    // BigTIFF, little and big endian
    assertTrue (aLeading.isValidContent (bytes ('I', 'I', 43, 0, 8, 0, 0, 0)));
    assertTrue (aLeading.isValidContent (bytes ('M', 'M', 0, 43, 0, 8, 0, 0)));
    // Byte order and magic number do not match
    assertFalse (aLeading.isValidContent (bytes ('I', 'I', 0, 42)));
    assertFalse (aLeading.isValidContent (bytes ('M', 'M', 42, 0)));
    // Plain text starting with the byte order mark
    assertFalse (aLeading.isValidContent (ascii ("IIxyz")));
    assertFalse (aLeading.isValidContent (ascii ("MMxyz")));

    final IPhiveContentValidator aFull = _full ("tif");
    final byte [] aTIFF = createImage ("tiff");
    assertTrue (aLeading.isValidContent (aTIFF));
    assertTrue (aFull.isValidContent (aTIFF));
    assertFalse (aFull.isValidContent (truncate (aTIFF)));
    assertFalse (aFull.isValidContent (bytes ('I', 'I', 42, 0, 8, 0, 0, 0)));
  }

  @Test
  public void testXLS ()
  {
    final IPhiveContentValidator aLeading = _leading ("xls");
    final byte [] aXLS = createCompoundFile ("Workbook", 4096);
    // OLE2 Compound File Binary header ([MS-CFB] 2.2)
    assertTrue (aLeading.isValidContent (aXLS));
    // The wrong signature used before 13.0.2
    assertFalse (aLeading.isValidContent (bytes (0xd0, 0xcd, 0x11, 0xe0, 0xa1, 0xb1, 0x1a, 0xe1)));
    // Truncated header
    assertFalse (aLeading.isValidContent (bytes (0xd0, 0xcf, 0x11, 0xe0)));

    final IPhiveContentValidator aFull = _full ("xls");
    assertTrue (aFull.isValidContent (aXLS));
    // BIFF5 workbooks use the stream name "Book"
    assertTrue (aFull.isValidContent (createCompoundFile ("Book", 4096)));
    // A Word document in the same container format
    final byte [] aDOC = createCompoundFile ("WordDocument", 4096);
    assertTrue (aLeading.isValidContent (aDOC));
    assertFalse (aFull.isValidContent (aDOC));
  }

  @Test
  public void testXLSX ()
  {
    final IPhiveContentValidator aLeading = _leading ("xlsx");
    final IPhiveContentValidator aFull = _full ("xlsx");
    // Leading bytes: any ZIP
    assertTrue (aLeading.isValidContent (createXlsx ()));
    assertTrue (aLeading.isValidContent (createDocx ()));
    assertTrue (aLeading.isValidContent (createZip ("readme.txt", "Hello")));
    assertFalse (aLeading.isValidContent (ascii ("PK\u0005\u0006")));
    // Full parse: only a SpreadsheetML package
    assertTrue (aFull.isValidContent (createXlsx ()));
    assertFalse (aFull.isValidContent (createDocx ()));
    assertFalse (aFull.isValidContent (createZip ("readme.txt", "Hello")));
    assertFalse (aFull.isValidContent (truncate (createXlsx ())));
    assertFalse (aFull.isValidContent (ascii ("<?xml version=\"1.0\"?><a/>")));
    assertFalse (aFull.isValidContent (new byte [0]));
  }

  @Test
  public void testXML ()
  {
    final IPhiveContentValidator aLeading = _leading ("xml");
    // With an XML declaration in UTF-8, with a UTF-8 BOM and in UTF-16 (BE and LE with BOM)
    assertTrue (aLeading.isValidContent (ascii ("<?xml version=\"1.0\"?><a/>")));
    assertTrue (aLeading.isValidContent (bytes (0xef, 0xbb, 0xbf, '<', '?', 'x', 'm', 'l')));
    assertTrue (aLeading.isValidContent ("<?xml version=\"1.0\"?><a/>".getBytes (StandardCharsets.UTF_16BE)));
    assertTrue (aLeading.isValidContent ("<?xml version=\"1.0\"?><a/>".getBytes (StandardCharsets.UTF_16)));
    // Documented limitation of the leading bytes check: the XML declaration is required
    assertFalse (aLeading.isValidContent (ascii ("<a/>")));
    assertFalse (aLeading.isValidContent (ascii ("%PDF-1.7")));

    final IPhiveContentValidator aFull = _full ("xml");
    // Any well-formed document - also without an XML declaration
    assertTrue (aFull.isValidContent (ascii ("<?xml version=\"1.0\"?><a/>")));
    assertTrue (aFull.isValidContent (ascii ("<a/>")));
    assertTrue (aFull.isValidContent (ascii ("\n  <!-- c --><a>x</a>")));
    assertTrue (aFull.isValidContent ("<?xml version=\"1.0\" encoding=\"UTF-16\"?><a/>".getBytes (StandardCharsets.UTF_16)));
    // Not well-formed
    assertFalse (aFull.isValidContent (ascii ("<?xml version=\"1.0\"?><a>")));
    assertFalse (aFull.isValidContent (ascii ("<?xml version=\"1.0\"?><a/><b/>")));
    assertFalse (aFull.isValidContent (ascii ("%PDF-1.7")));
    assertFalse (aFull.isValidContent (new byte [0]));
  }
}
