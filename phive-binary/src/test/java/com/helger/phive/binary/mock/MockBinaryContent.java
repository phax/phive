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
package com.helger.phive.binary.mock;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

import javax.imageio.ImageIO;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.io.nonblocking.NonBlockingByteArrayOutputStream;
import com.helger.phive.binary.validator.OLE2ContentValidator;
import com.helger.phive.binary.validator.OOXMLContentValidator;

/**
 * Creates synthetic test content in memory.
 *
 * @author Philip Helger
 */
@Immutable
public final class MockBinaryContent
{
  public static final long CFB_END_OF_CHAIN = 0xfffffffeL;
  public static final long CFB_FREE_SECTOR = 0xffffffffL;
  public static final long CFB_FAT_SECTOR = 0xfffffffdL;
  public static final long CFB_NO_STREAM = 0xffffffffL;
  /** Offset of the FAT sector in the compound file created by {@link #createCompoundFile} */
  public static final int CFB_FAT_OFFSET = 512;
  /** Offset of the directory sector in the compound file created by {@link #createCompoundFile} */
  public static final int CFB_DIRECTORY_OFFSET = 1024;

  private MockBinaryContent ()
  {}

  @NonNull
  public static byte [] ascii (@NonNull final String s)
  {
    return s.getBytes (StandardCharsets.ISO_8859_1);
  }

  @NonNull
  public static byte [] bytes (final int... aValues)
  {
    final byte [] ret = new byte [aValues.length];
    for (int i = 0; i < aValues.length; ++i)
      ret[i] = (byte) aValues[i];
    return ret;
  }

  /**
   * Create a ZIP archive.
   *
   * @param aNamesAndContents
   *        Alternating entry name and entry content.
   * @return The archive
   */
  @NonNull
  public static byte [] createZip (@NonNull final String... aNamesAndContents)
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
    catch (final IOException ex)
    {
      throw new UncheckedIOException (ex);
    }
  }

  /**
   * @return The content of a minimal content types part with one override for the main part
   */
  @NonNull
  public static String createContentTypes (@NonNull final String sMainContentType)
  {
    return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
           "<Types xmlns=\"" +
           OOXMLContentValidator.NS_CONTENT_TYPES +
           "\">" +
           "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
           "<Override PartName=\"/main.xml\" ContentType=\"" +
           sMainContentType +
           "\"/></Types>";
  }

  @NonNull
  public static byte [] createXlsx ()
  {
    return createZip ("[Content_Types].xml",
                      createContentTypes (OOXMLContentValidator.CONTENT_TYPE_SPREADSHEETML_WORKBOOK),
                      "xl/workbook.xml",
                      "<workbook/>");
  }

  @NonNull
  public static byte [] createDocx ()
  {
    return createZip ("[Content_Types].xml",
                      createContentTypes (OOXMLContentValidator.CONTENT_TYPE_WORDPROCESSINGML_DOCUMENT),
                      "word/document.xml",
                      "<document/>");
  }

  public static void setUInt16 (@NonNull final byte [] aData, final int nOffset, final int nValue)
  {
    aData[nOffset] = (byte) nValue;
    aData[nOffset + 1] = (byte) (nValue >> 8);
  }

  public static void setUInt32 (@NonNull final byte [] aData, final int nOffset, final long nValue)
  {
    for (int i = 0; i < 4; ++i)
      aData[nOffset + i] = (byte) (nValue >> (8 * i));
  }

  private static void _setDirectoryEntry (@NonNull final byte [] aData,
                                          final int nOffset,
                                          @NonNull final String sName,
                                          final int nObjectType,
                                          final long nChildID,
                                          final long nStreamSize)
  {
    final byte [] aName = sName.getBytes (StandardCharsets.UTF_16LE);
    System.arraycopy (aName, 0, aData, nOffset, aName.length);
    // Including the terminating null character
    setUInt16 (aData, nOffset + 64, aName.length + 2);
    aData[nOffset + 66] = (byte) nObjectType;
    // Black
    aData[nOffset + 67] = 1;
    setUInt32 (aData, nOffset + 68, CFB_NO_STREAM);
    setUInt32 (aData, nOffset + 72, CFB_NO_STREAM);
    setUInt32 (aData, nOffset + 76, nChildID);
    setUInt32 (aData, nOffset + 120, nStreamSize);
  }

  /**
   * Create a minimal OLE2 compound file ([MS-CFB], version 3, 512 byte sectors): the header, one
   * FAT sector (sector 0) and one directory sector (sector 1) with the root storage and one stream
   * directly below it. The stream content itself is not contained.
   *
   * @param sStreamName
   *        The name of the stream below the root storage.
   * @param nStreamSize
   *        The size of the stream as declared in its directory entry.
   * @return The compound file
   */
  @NonNull
  public static byte [] createCompoundFile (@NonNull final String sStreamName, final long nStreamSize)
  {
    final byte [] ret = new byte [3 * 512];
    System.arraycopy (OLE2ContentValidator.SIGNATURE, 0, ret, 0, OLE2ContentValidator.SIGNATURE.length);
    // Minor version, major version, byte order, sector shift, mini sector shift
    setUInt16 (ret, 24, 0x3e);
    setUInt16 (ret, 26, 3);
    setUInt16 (ret, 28, 0xfffe);
    setUInt16 (ret, 30, 9);
    setUInt16 (ret, 32, 6);
    // One FAT sector, directory starts at sector 1, mini stream cutoff, no mini FAT, no DIFAT
    setUInt32 (ret, 44, 1);
    setUInt32 (ret, 48, 1);
    setUInt32 (ret, 56, 0x1000);
    setUInt32 (ret, 60, CFB_END_OF_CHAIN);
    setUInt32 (ret, 68, CFB_END_OF_CHAIN);
    // The header DIFAT: the FAT is sector 0
    setUInt32 (ret, 76, 0);
    for (int i = 1; i < 109; ++i)
      setUInt32 (ret, 76 + i * 4, CFB_FREE_SECTOR);
    // The FAT: sector 0 is the FAT itself, sector 1 (directory) ends its chain
    setUInt32 (ret, CFB_FAT_OFFSET, CFB_FAT_SECTOR);
    setUInt32 (ret, CFB_FAT_OFFSET + 4, CFB_END_OF_CHAIN);
    for (int i = 2; i < 128; ++i)
      setUInt32 (ret, CFB_FAT_OFFSET + i * 4, CFB_FREE_SECTOR);
    // The directory: root storage with the stream as its only child
    _setDirectoryEntry (ret, CFB_DIRECTORY_OFFSET, "Root Entry", 5, 1, 0);
    _setDirectoryEntry (ret, CFB_DIRECTORY_OFFSET + 128, sStreamName, 2, CFB_NO_STREAM, nStreamSize);
    return ret;
  }

  /**
   * @return An image of 20 x 10 pixels, written by the JDK image writer of the format
   */
  @NonNull
  public static byte [] createImage (@NonNull final String sFormatName)
  {
    final BufferedImage aImage = new BufferedImage (20, 10, BufferedImage.TYPE_INT_RGB);
    for (int x = 0; x < 20; ++x)
      for (int y = 0; y < 10; ++y)
        aImage.setRGB (x, y, (x * 12) << 16 | (y * 25) << 8 | 0x80);
    try (final NonBlockingByteArrayOutputStream aBAOS = new NonBlockingByteArrayOutputStream ())
    {
      if (!ImageIO.write (aImage, sFormatName, aBAOS))
        throw new IllegalStateException ("No image writer for " + sFormatName);
      return aBAOS.toByteArray ();
    }
    catch (final IOException ex)
    {
      throw new UncheckedIOException (ex);
    }
  }

  /**
   * @return The first half of the provided data
   */
  @NonNull
  public static byte [] truncate (@NonNull final byte [] aData)
  {
    final byte [] ret = new byte [aData.length / 2];
    System.arraycopy (aData, 0, ret, 0, ret.length);
    return ret;
  }
}
