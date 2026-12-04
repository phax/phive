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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import org.jspecify.annotations.NonNull;
import org.junit.Test;

import com.helger.base.io.nonblocking.NonBlockingByteArrayOutputStream;
import com.helger.phive.binary.EPhiveContentValidationMode;
import com.helger.phive.binary.FileFormatRegistry;
import com.helger.phive.binary.IFileFormatDescriptor;
import com.helger.phive.binary.IPhiveContentValidator;

/**
 * Test the content validators of all predefined file format descriptors with valid and invalid
 * leading bytes.
 *
 * @author Philip Helger
 */
public final class FileFormatDescriptorContentValidatorTest
{
  private static final String CT_WORKBOOK = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml";
  private static final String CT_DOCUMENT = "application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml";

  @NonNull
  private static IFileFormatDescriptor _get (@NonNull final String sFileExt)
  {
    final IFileFormatDescriptor ret = FileFormatRegistry.getInstance ().getFileFormatDescriptorByFileExtension (sFileExt);
    assertNotNull (sFileExt, ret);
    return ret;
  }

  @NonNull
  private static IPhiveContentValidator _leading (@NonNull final String sFileExt)
  {
    final IPhiveContentValidator ret = _get (sFileExt).findContentValidator (EPhiveContentValidationMode.LEADING_BYTES);
    assertNotNull (sFileExt, ret);
    return ret;
  }

  @NonNull
  private static byte [] _bytes (final int... aValues)
  {
    final byte [] ret = new byte [aValues.length];
    for (int i = 0; i < aValues.length; ++i)
      ret[i] = (byte) aValues[i];
    return ret;
  }

  @NonNull
  private static byte [] _ascii (@NonNull final String s)
  {
    return s.getBytes (StandardCharsets.ISO_8859_1);
  }

  @NonNull
  private static String _contentTypes (@NonNull final String sMainContentType)
  {
    return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
           "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
           "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
           "<Override PartName=\"/main.xml\" ContentType=\"" +
           sMainContentType +
           "\"/></Types>";
  }

  /**
   * Create a ZIP archive in memory.
   *
   * @param aNamesAndContents
   *        Alternating entry name and entry content.
   */
  @NonNull
  private static byte [] _zip (@NonNull final String... aNamesAndContents) throws IOException
  {
    try (final NonBlockingByteArrayOutputStream aBAOS = new NonBlockingByteArrayOutputStream ())
    {
      try (final ZipOutputStream aZOS = new ZipOutputStream (aBAOS))
      {
        for (int i = 0; i < aNamesAndContents.length; i += 2)
        {
          aZOS.putNextEntry (new ZipEntry (aNamesAndContents[i]));
          aZOS.write (aNamesAndContents[i + 1].getBytes (StandardCharsets.UTF_8));
          aZOS.closeEntry ();
        }
      }
      return aBAOS.toByteArray ();
    }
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
  public void testGIF ()
  {
    final IPhiveContentValidator aCV = _leading ("gif");
    assertTrue (aCV.isValidContent (_ascii ("GIF87a....")));
    assertTrue (aCV.isValidContent (_ascii ("GIF89a....")));
    assertFalse (aCV.isValidContent (_ascii ("GIF88a....")));
    assertFalse (aCV.isValidContent (_ascii ("GIF8")));
    assertFalse (aCV.isValidContent (new byte [0]));
  }

  @Test
  public void testJPG ()
  {
    final IPhiveContentValidator aCV = _leading ("jpg");
    assertSame (_get ("jpg"), _get ("jpeg"));
    // SOI followed by an APP0 (JFIF) or APP1 (Exif) marker
    assertTrue (aCV.isValidContent (_bytes (0xff, 0xd8, 0xff, 0xe0, 0x00, 0x10)));
    assertTrue (aCV.isValidContent (_bytes (0xff, 0xd8, 0xff, 0xe1, 0x00, 0x10)));
    // SOI without a following marker
    assertFalse (aCV.isValidContent (_bytes (0xff, 0xd8, 0x00, 0x00)));
    assertFalse (aCV.isValidContent (_bytes (0xff, 0xd8)));
    assertFalse (aCV.isValidContent (new byte [0]));
  }

  @Test
  public void testPDF ()
  {
    final IPhiveContentValidator aCV = _leading ("pdf");
    assertTrue (aCV.isValidContent (_ascii ("%PDF-1.7\n%...")));
    assertFalse (aCV.isValidContent (_ascii ("%PdF-1.7")));
    assertFalse (aCV.isValidContent (_ascii (" %PDF-1.7")));
    assertFalse (aCV.isValidContent (new byte [0]));
  }

  @Test
  public void testPNG ()
  {
    final IPhiveContentValidator aCV = _leading ("png");
    assertTrue (aCV.isValidContent (_bytes (0x89, 'P', 'N', 'G', 0x0d, 0x0a, 0x1a, 0x0a, 0x00)));
    // Line ending converted by a text transfer
    assertFalse (aCV.isValidContent (_bytes (0x89, 'P', 'N', 'G', 0x0a, 0x1a, 0x0a, 0x00)));
    assertFalse (aCV.isValidContent (_ascii ("PNG")));
  }

  @Test
  public void testPSD ()
  {
    final IPhiveContentValidator aCV = _leading ("psd");
    assertTrue (aCV.isValidContent (_ascii ("8BPS\u0000\u0001")));
    assertFalse (aCV.isValidContent (_ascii ("8BPX")));
  }

  @Test
  public void testTIFF ()
  {
    final IPhiveContentValidator aCV = _leading ("tif");
    assertSame (_get ("tif"), _get ("tiff"));
    // TIFF, little and big endian
    assertTrue (aCV.isValidContent (_bytes ('I', 'I', 42, 0, 8, 0, 0, 0)));
    assertTrue (aCV.isValidContent (_bytes ('M', 'M', 0, 42, 0, 0, 0, 8)));
    // BigTIFF, little and big endian
    assertTrue (aCV.isValidContent (_bytes ('I', 'I', 43, 0, 8, 0, 0, 0)));
    assertTrue (aCV.isValidContent (_bytes ('M', 'M', 0, 43, 0, 8, 0, 0)));
    // Byte order and magic number do not match
    assertFalse (aCV.isValidContent (_bytes ('I', 'I', 0, 42)));
    assertFalse (aCV.isValidContent (_bytes ('M', 'M', 42, 0)));
    // Plain text starting with the byte order mark
    assertFalse (aCV.isValidContent (_ascii ("IIxyz")));
    assertFalse (aCV.isValidContent (_ascii ("MMxyz")));
  }

  @Test
  public void testXLS ()
  {
    final IPhiveContentValidator aCV = _leading ("xls");
    // OLE2 Compound File Binary header ([MS-CFB] 2.2)
    assertTrue (aCV.isValidContent (_bytes (0xd0, 0xcf, 0x11, 0xe0, 0xa1, 0xb1, 0x1a, 0xe1, 0x00, 0x00)));
    // The wrong signature used before 13.0.2
    assertFalse (aCV.isValidContent (_bytes (0xd0, 0xcd, 0x11, 0xe0, 0xa1, 0xb1, 0x1a, 0xe1)));
    // Truncated header
    assertFalse (aCV.isValidContent (_bytes (0xd0, 0xcf, 0x11, 0xe0)));
  }

  @Test
  public void testXLSX () throws IOException
  {
    final IFileFormatDescriptor aXLSX = _get ("xlsx");
    final IPhiveContentValidator aSpeed = aXLSX.getContentValidatorFavourSpeed ();
    final IPhiveContentValidator aAccuracy = aXLSX.getContentValidatorFavourAccuracy ();
    assertSame (aXLSX.findContentValidator (EPhiveContentValidationMode.LEADING_BYTES), aSpeed);
    assertSame (aXLSX.findContentValidator (EPhiveContentValidationMode.FULL_PARSE), aAccuracy);

    final byte [] aXlsx = _zip ("[Content_Types].xml", _contentTypes (CT_WORKBOOK), "xl/workbook.xml", "<workbook/>");
    final byte [] aDocx = _zip ("[Content_Types].xml", _contentTypes (CT_DOCUMENT), "word/document.xml", "<document/>");
    final byte [] aPlainZip = _zip ("readme.txt", "Hello");
    final byte [] aTruncated = new byte [aXlsx.length / 2];
    System.arraycopy (aXlsx, 0, aTruncated, 0, aTruncated.length);

    // Leading bytes: any ZIP
    assertTrue (aSpeed.isValidContent (aXlsx));
    assertTrue (aSpeed.isValidContent (aDocx));
    assertTrue (aSpeed.isValidContent (aPlainZip));
    assertFalse (aSpeed.isValidContent (_ascii ("PK\u0005\u0006")));

    // Full parse: only a SpreadsheetML package
    assertTrue (aAccuracy.isValidContent (aXlsx));
    assertFalse (aAccuracy.isValidContent (aDocx));
    assertFalse (aAccuracy.isValidContent (aPlainZip));
    assertFalse (aAccuracy.isValidContent (aTruncated));
    assertFalse (aAccuracy.isValidContent (_ascii ("<?xml version=\"1.0\"?><a/>")));
    assertFalse (aAccuracy.isValidContent (new byte [0]));
  }

  @Test
  public void testXML ()
  {
    final IFileFormatDescriptor aXML = _get ("xml");
    final IPhiveContentValidator aCV = _leading ("xml");
    assertEquals (1, aXML.getAllContentValidators ().size ());
    // With an XML declaration in UTF-8, with a UTF-8 BOM and in UTF-16 (BE and LE with BOM)
    assertTrue (aCV.isValidContent (_ascii ("<?xml version=\"1.0\"?><a/>")));
    assertTrue (aCV.isValidContent (_bytes (0xef, 0xbb, 0xbf, '<', '?', 'x', 'm', 'l')));
    assertTrue (aCV.isValidContent ("<?xml version=\"1.0\"?><a/>".getBytes (StandardCharsets.UTF_16BE)));
    assertTrue (aCV.isValidContent ("<?xml version=\"1.0\"?><a/>".getBytes (StandardCharsets.UTF_16)));
    // Documented limitation of the leading bytes check: the XML declaration is required
    assertFalse (aCV.isValidContent (_ascii ("<a/>")));
    assertFalse (aCV.isValidContent (_ascii ("%PDF-1.7")));
  }
}
