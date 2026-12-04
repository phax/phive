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

import java.io.IOException;
import java.io.InputStream;
import java.util.zip.ZipEntry;

import javax.xml.parsers.ParserConfigurationException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.xml.sax.Attributes;
import org.xml.sax.SAXException;
import org.xml.sax.helpers.DefaultHandler;

import com.helger.annotation.Nonempty;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.iface.IHasInputStream;
import com.helger.base.io.nonblocking.NonBlockingByteArrayInputStream;
import com.helger.base.state.EContinue;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.base.wrapper.Wrapper;
import com.helger.io.zip.EZipWalkResult;
import com.helger.io.zip.IZipWalkerCallback;
import com.helger.io.zip.ZipWalkResult;
import com.helger.io.zip.ZipWalker;
import com.helger.io.zip.ZipWalkerSettings;
import com.helger.phive.binary.EPhiveContentValidationMode;
import com.helger.phive.binary.IPhiveContentValidator;

/**
 * A content validator for {@link EPhiveContentValidationMode#FULL_PARSE} of Office Open XML
 * packages (ECMA-376 / ISO/IEC 29500), like XLSX and DOCX. The content is valid if it is a ZIP
 * archive whose content types part (<code>[Content_Types].xml</code>) is well-formed and declares
 * the expected content type of the main part (parsed with a secure SAX parser). The archive is
 * walked as a stream with the limits of the {@link ZipWalkerSettings}, so that ZIP bombs are
 * refused, and the walk stops after the content types part.
 *
 * @author Philip Helger
 * @since 13.0.2
 */
@Immutable
public class OOXMLContentValidator implements IPhiveContentValidator
{
  /** The name of the part with the content types of an Office Open XML package */
  public static final String CONTENT_TYPES_PART = "[Content_Types].xml";
  /** The content type of the main part of a SpreadsheetML workbook (XLSX) */
  public static final String CONTENT_TYPE_SPREADSHEETML_WORKBOOK = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml";
  /** The content type of the main part of a WordprocessingML document (DOCX) */
  public static final String CONTENT_TYPE_WORDPROCESSINGML_DOCUMENT = "application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml";
  /** The namespace URI of the content types part */
  public static final String NS_CONTENT_TYPES = "http://schemas.openxmlformats.org/package/2006/content-types";
  /** The maximum number of bytes read from the content types part */
  public static final int MAX_CONTENT_TYPES_BYTES = 1024 * 1024;

  private final String m_sMainContentType;
  private final ZipWalkerSettings m_aZipWalkerSettings;

  /**
   * Constructor with the default {@link ZipWalkerSettings}.
   *
   * @param sMainContentType
   *        The content type the main part must have. May neither be <code>null</code> nor empty.
   */
  public OOXMLContentValidator (@NonNull @Nonempty final String sMainContentType)
  {
    this (sMainContentType, new ZipWalkerSettings ());
  }

  /**
   * Constructor
   *
   * @param sMainContentType
   *        The content type the main part must have. May neither be <code>null</code> nor empty.
   * @param aZipWalkerSettings
   *        The limits for walking the ZIP archive. A copy is stored. May not be <code>null</code>.
   */
  public OOXMLContentValidator (@NonNull @Nonempty final String sMainContentType,
                                @NonNull final ZipWalkerSettings aZipWalkerSettings)
  {
    ValueEnforcer.notEmpty (sMainContentType, "MainContentType");
    ValueEnforcer.notNull (aZipWalkerSettings, "ZipWalkerSettings");
    m_sMainContentType = sMainContentType;
    m_aZipWalkerSettings = aZipWalkerSettings.getClone ();
  }

  /**
   * Check if the content types part declares the main content type - in a <code>Default</code> (by
   * file extension) or <code>Override</code> (by part name) element.
   */
  private boolean _containsMainContentType (@NonNull final byte [] aContentTypes)
  {
    final Wrapper <Boolean> aFound = new Wrapper <> (Boolean.FALSE);
    final DefaultHandler aHandler = new DefaultHandler ()
    {
      @Override
      public void startElement (final String sURI,
                                final String sLocalName,
                                final String sQName,
                                final Attributes aAttrs)
      {
        if (NS_CONTENT_TYPES.equals (sURI) &&
            ("Override".equals (sLocalName) || "Default".equals (sLocalName)) &&
            m_sMainContentType.equals (aAttrs.getValue ("ContentType")))
          aFound.set (Boolean.TRUE);
      }
    };
    try
    {
      SecureSAXParserHelper.parse (new NonBlockingByteArrayInputStream (aContentTypes), aHandler);
    }
    catch (final IOException | SAXException | ParserConfigurationException ex)
    {
      // Not well-formed or truncated
      return false;
    }
    return aFound.get ().booleanValue ();
  }

  private boolean _isValid (@Nullable final InputStream aIS)
  {
    if (aIS == null)
      return false;

    final Wrapper <Boolean> aFound = new Wrapper <> (Boolean.FALSE);
    final IZipWalkerCallback aCallback = (final String sPath,
                                          final ZipEntry aEntry,
                                          final int nDepth,
                                          final InputStream aEntryIS) -> {
      if (!CONTENT_TYPES_PART.equals (sPath))
        return EContinue.CONTINUE;

      // A package has exactly one content types part - no need to read further
      final byte [] aContentTypes = aEntryIS.readNBytes (MAX_CONTENT_TYPES_BYTES);
      aFound.set (Boolean.valueOf (_containsMainContentType (aContentTypes)));
      return EContinue.BREAK;
    };
    // Closes the stream
    final ZipWalkResult aResult = ZipWalker.walk (aIS, m_aZipWalkerSettings, aCallback);
    // A broken archive or one that exceeds the limits is no valid package, even if the content
    // types part was found before the problem
    if (aResult.isFailure () && aResult.getResult () != EZipWalkResult.STOPPED_BY_CALLBACK)
      return false;
    return aFound.get ().booleanValue ();
  }

  /**
   * @return The content type the main part must have. Neither <code>null</code> nor empty.
   */
  @NonNull
  @Nonempty
  public final String getMainContentType ()
  {
    return m_sMainContentType;
  }

  public boolean isValidContent (@NonNull final byte [] aData)
  {
    ValueEnforcer.notNull (aData, "Data");
    return _isValid (new NonBlockingByteArrayInputStream (aData));
  }

  @Override
  public boolean isValidContent (@NonNull final IHasInputStream aContent)
  {
    ValueEnforcer.notNull (aContent, "Content");
    return _isValid (aContent.getBufferedInputStream ());
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (null).append ("MainContentType", m_sMainContentType)
                                       .append ("ZipWalkerSettings", m_aZipWalkerSettings)
                                       .getToString ();
  }
}
