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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.zip.ZipEntry;

import org.jspecify.annotations.NonNull;

import com.helger.base.array.ArrayHelper;
import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;
import com.helger.base.state.EContinue;
import com.helger.base.wrapper.Wrapper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.io.zip.EZipWalkResult;
import com.helger.io.zip.IZipWalkerCallback;
import com.helger.io.zip.ZipWalkResult;
import com.helger.io.zip.ZipWalker;
import com.helger.io.zip.ZipWalkerSettings;
import com.helger.mime.CMimeType;
import com.helger.phive.binary.AbstractFileFormatDescriptor;
import com.helger.phive.binary.EPhiveContentValidationMode;
import com.helger.phive.binary.IPhiveContentValidator;

/**
 * File format descriptor for Excel XLSX files (Office Open XML SpreadsheetML).
 * <ul>
 * <li>{@link EPhiveContentValidationMode#LEADING_BYTES} only checks the ZIP header and therefore
 * accepts any ZIP archive (e.g. also a Word DOCX).</li>
 * <li>{@link EPhiveContentValidationMode#FULL_PARSE} walks the ZIP archive and checks that its
 * <code>[Content_Types].xml</code> declares the SpreadsheetML workbook content type.</li>
 * </ul>
 *
 * @author Philip Helger
 */
public class FileFormatDescriptorXLSX extends AbstractFileFormatDescriptor
{
  public static final String NAME = "Excel Document";
  private static final byte [] MIME_ID_XLSX = { 0x50, 0x4b, 0x03, 0x04 };

  /** The name of the part with the content types of an Office Open XML package */
  private static final String CONTENT_TYPES_PART = "[Content_Types].xml";
  /** The content type of the main part of a SpreadsheetML workbook (ECMA-376 / ISO/IEC 29500) */
  private static final String CONTENT_TYPE_WORKBOOK = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml";
  /** The maximum number of bytes read from [Content_Types].xml */
  private static final int MAX_CONTENT_TYPES_BYTES = 1024 * 1024;

  @NonNull
  private static byte [] _readUpTo (@NonNull final InputStream aIS, final int nMaxBytes) throws IOException
  {
    return aIS.readNBytes (nMaxBytes);
  }

  private static boolean _isXlsxPackage (@NonNull final byte [] aData)
  {
    // Fail fast on anything that is not a ZIP
    if (!ArrayHelper.startsWith (aData, MIME_ID_XLSX))
      return false;

    final Wrapper <Boolean> aFound = new Wrapper <> (Boolean.FALSE);
    final IZipWalkerCallback aCallback = (final String sPath,
                                          final ZipEntry aEntry,
                                          final int nDepth,
                                          final InputStream aIS) -> {
      if (!CONTENT_TYPES_PART.equals (sPath))
        return EContinue.CONTINUE;

      // An OOXML package has exactly one content types part - no need to read further
      final byte [] aContentTypes = _readUpTo (aIS, MAX_CONTENT_TYPES_BYTES);
      aFound.set (Boolean.valueOf (new String (aContentTypes, StandardCharsets.UTF_8).contains (CONTENT_TYPE_WORKBOOK)));
      return EContinue.BREAK;
    };
    final ZipWalkResult aResult = ZipWalker.walk (new NonBlockingByteArrayInputStream (aData),
                                                  new ZipWalkerSettings (),
                                                  aCallback);
    // A broken archive or one that exceeds the limits is no valid XLSX, even if the content types
    // part was found before the problem
    if (aResult.isFailure () && aResult.getResult () != EZipWalkResult.STOPPED_BY_CALLBACK)
      return false;
    return aFound.get ().booleanValue ();
  }

  @NonNull
  private static Map <EPhiveContentValidationMode, IPhiveContentValidator> _getContentValidators ()
  {
    final Map <EPhiveContentValidationMode, IPhiveContentValidator> ret = new CommonsHashMap <> ();
    ret.put (EPhiveContentValidationMode.LEADING_BYTES, data -> ArrayHelper.startsWith (data, MIME_ID_XLSX));
    ret.put (EPhiveContentValidationMode.FULL_PARSE, FileFormatDescriptorXLSX::_isXlsxPackage);
    return ret;
  }

  public FileFormatDescriptorXLSX ()
  {
    super (NAME,
           "XLSX",
           new CommonsArrayList <> ("xlsx"),
           new CommonsArrayList <> (CMimeType.APPLICATION_MS_EXCEL_2007.getAsString ()),
           _getContentValidators ());
  }
}
