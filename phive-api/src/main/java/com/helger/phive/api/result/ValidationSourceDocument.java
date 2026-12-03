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
package com.helger.phive.api.result;

import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.helger.annotation.Nonempty;
import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.base.array.bytes.ByteArrayWrapper;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.io.iface.IHasInputStream;
import com.helger.base.string.StringHelper;
import com.helger.base.string.StringHex;
import com.helger.base.tostring.ToStringGenerator;
import com.helger.io.file.FilenameHelper;
import com.helger.phive.api.source.IValidationSource;

/**
 * The validated source document of a validation report: an optional file name, the MIME type, an
 * optional description, the size and the SHA-256 hash of the content. These values are shown in the
 * human readable reports (HTML and PDF). The content itself is not kept in memory: only an optional
 * reference to it ({@link #getContent()}) is kept, so that the PDF report can embed it. The size and
 * the hash are calculated when the object is created.
 *
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public final class ValidationSourceDocument
{
  /** The name of the digest algorithm used */
  public static final String DIGEST_ALGORITHM = "SHA-256";

  private static final Logger LOGGER = LoggerFactory.getLogger (ValidationSourceDocument.class);
  private static final int BUFFER_SIZE = 16 * 1024;

  private final String m_sFileName;
  private final String m_sMimeType;
  private final String m_sDescription;
  private final long m_nSize;
  private final String m_sSha256Hex;
  private final IHasInputStream m_aContent;

  /**
   * Constructor for already known values. Use the static <code>create...</code> methods to calculate
   * the size and the hash from the content.
   *
   * @param sFileName
   *        The optional file name of the source document. May be <code>null</code>.
   * @param sMimeType
   *        The MIME type of the source document, e.g. <code>application/xml</code>. May neither be
   *        <code>null</code> nor empty.
   * @param sDescription
   *        The optional description of the source document. May be <code>null</code>.
   * @param nSize
   *        The size of the content in bytes. Must be &ge; 0.
   * @param sSha256Hex
   *        The SHA-256 hash of the content as lower case hex string. May neither be
   *        <code>null</code> nor empty.
   * @param aContent
   *        The optional reference to the content, used to embed it into a PDF. It must be readable
   *        multiple times and must deliver the content the size and the hash were calculated from.
   *        May be <code>null</code>.
   */
  public ValidationSourceDocument (@Nullable final String sFileName,
                                   @NonNull @Nonempty final String sMimeType,
                                   @Nullable final String sDescription,
                                   @Nonnegative final long nSize,
                                   @NonNull @Nonempty final String sSha256Hex,
                                   @Nullable final IHasInputStream aContent)
  {
    ValueEnforcer.notEmpty (sMimeType, "MimeType");
    ValueEnforcer.isGE0 (nSize, "Size");
    ValueEnforcer.notEmpty (sSha256Hex, "Sha256Hex");
    if (aContent != null)
      ValueEnforcer.isTrue (aContent.isReadMultiple (), "Content must be readable multiple times");
    m_sFileName = sFileName;
    m_sMimeType = sMimeType;
    m_sDescription = sDescription;
    m_nSize = nSize;
    m_sSha256Hex = sSha256Hex;
    m_aContent = aContent;
  }

  /**
   * @return The file name of the source document. May be <code>null</code>.
   */
  @Nullable
  public String getFileName ()
  {
    return m_sFileName;
  }

  public boolean hasFileName ()
  {
    return StringHelper.isNotEmpty (m_sFileName);
  }

  /**
   * @return The MIME type of the source document. Neither <code>null</code> nor empty.
   */
  @NonNull
  @Nonempty
  public String getMimeType ()
  {
    return m_sMimeType;
  }

  /**
   * @return The description of the source document. May be <code>null</code>.
   */
  @Nullable
  public String getDescription ()
  {
    return m_sDescription;
  }

  public boolean hasDescription ()
  {
    return StringHelper.isNotEmpty (m_sDescription);
  }

  /**
   * @return The size of the source document in bytes. Always &ge; 0.
   */
  @Nonnegative
  public long getSize ()
  {
    return m_nSize;
  }

  /**
   * @return The SHA-256 hash of the content as lower case hex string (64 characters). Never
   *         <code>null</code>.
   */
  @NonNull
  @Nonempty
  public String getSha256Hex ()
  {
    return m_sSha256Hex;
  }

  /**
   * @return The reference to the content, that can be read multiple times. May be
   *         <code>null</code> if the content is not available. The content is only read when it is
   *         needed, e.g. to embed it into a PDF.
   */
  @Nullable
  public IHasInputStream getContent ()
  {
    return m_aContent;
  }

  public boolean hasContent ()
  {
    return m_aContent != null;
  }

  @Override
  public String toString ()
  {
    return new ToStringGenerator (null).appendIfNotNull ("FileName", m_sFileName)
                                       .append ("MimeType", m_sMimeType)
                                       .appendIfNotNull ("Description", m_sDescription)
                                       .append ("Size", m_nSize)
                                       .append ("Sha256", m_sSha256Hex)
                                       .append ("HasContent", hasContent ())
                                       .getToString ();
  }

  @NonNull
  private static MessageDigest _createMessageDigest ()
  {
    try
    {
      return MessageDigest.getInstance (DIGEST_ALGORITHM);
    }
    catch (final NoSuchAlgorithmException ex)
    {
      // SHA-256 must be supported by every Java platform
      throw new IllegalStateException ("Message digest " + DIGEST_ALGORITHM + " is not available", ex);
    }
  }

  /**
   * Calculate the SHA-256 hash of the provided bytes.
   *
   * @param aContent
   *        The content to hash. May not be <code>null</code>.
   * @return The lower case hex encoded hash. Never <code>null</code>.
   */
  @NonNull
  @Nonempty
  public static String getSha256Hex (final byte @NonNull [] aContent)
  {
    ValueEnforcer.notNull (aContent, "Content");
    return StringHex.getHexEncoded (_createMessageDigest ().digest (aContent));
  }

  /**
   * Create a source document from a byte array. Size and hash are calculated immediately. The byte
   * array is not copied and must not be modified afterwards, because it is referenced as the content
   * to embed into a PDF.
   *
   * @param aContent
   *        The content of the source document. May not be <code>null</code>.
   * @param sFileName
   *        The optional file name of the source document. May be <code>null</code>.
   * @param sMimeType
   *        The MIME type of the source document, e.g. <code>application/xml</code>. May neither be
   *        <code>null</code> nor empty.
   * @param sDescription
   *        The optional description of the source document. May be <code>null</code>.
   * @return The new source document. Never <code>null</code>.
   */
  @NonNull
  public static ValidationSourceDocument create (final byte @NonNull [] aContent,
                                                 @Nullable final String sFileName,
                                                 @NonNull @Nonempty final String sMimeType,
                                                 @Nullable final String sDescription)
  {
    ValueEnforcer.notNull (aContent, "Content");
    return new ValidationSourceDocument (sFileName,
                                         sMimeType,
                                         sDescription,
                                         aContent.length,
                                         getSha256Hex (aContent),
                                         new ByteArrayWrapper (aContent, false));
  }

  /**
   * Create a source document from a stream provider, e.g. a file or another readable resource. The
   * content is read once in a streaming way to calculate size and hash, so it is never completely
   * held in memory. If the stream provider can be read multiple times, it is kept as the content to
   * embed into a PDF.
   *
   * @param aContent
   *        The content of the source document. May not be <code>null</code>.
   * @param sFileName
   *        The optional file name of the source document. May be <code>null</code>.
   * @param sMimeType
   *        The MIME type of the source document, e.g. <code>application/xml</code>. May neither be
   *        <code>null</code> nor empty.
   * @param sDescription
   *        The optional description of the source document. May be <code>null</code>.
   * @return <code>null</code> if the content could not be read.
   */
  @Nullable
  public static ValidationSourceDocument create (@NonNull final IHasInputStream aContent,
                                                 @Nullable final String sFileName,
                                                 @NonNull @Nonempty final String sMimeType,
                                                 @Nullable final String sDescription)
  {
    ValueEnforcer.notNull (aContent, "Content");
    ValueEnforcer.notEmpty (sMimeType, "MimeType");

    final MessageDigest aMD = _createMessageDigest ();
    long nSize = 0;
    try (final InputStream aIS = aContent.getInputStream ())
    {
      if (aIS == null)
      {
        LOGGER.error ("Failed to open the content of validation source document '" + sFileName + "'");
        return null;
      }
      final byte [] aBuffer = new byte [BUFFER_SIZE];
      int nRead;
      while ((nRead = aIS.read (aBuffer)) >= 0)
      {
        aMD.update (aBuffer, 0, nRead);
        nSize += nRead;
      }
    }
    catch (final IOException ex)
    {
      LOGGER.error ("Failed to read the content of validation source document '" + sFileName + "'", ex);
      return null;
    }
    return new ValidationSourceDocument (sFileName,
                                         sMimeType,
                                         sDescription,
                                         nSize,
                                         StringHex.getHexEncoded (aMD.digest ()),
                                         aContent.isReadMultiple () ? aContent : null);
  }

  /**
   * Create a source document from a validation source. This only works, if the validation source
   * provides its original content ({@link IValidationSource#getOriginalContent()}), because a hash
   * over a serialised DOM node or over a part of the document does not match the original document.
   * The file name is the system ID of the validation source without any path.
   *
   * @param aSource
   *        The validation source. May not be <code>null</code>.
   * @param sMimeType
   *        The MIME type of the source document, e.g. <code>application/xml</code>. May neither be
   *        <code>null</code> nor empty.
   * @param sDescription
   *        The optional description of the source document. May be <code>null</code>.
   * @return <code>null</code> if the validation source does not provide its original content or if
   *         it could not be read.
   */
  @Nullable
  public static ValidationSourceDocument createFromValidationSource (@NonNull final IValidationSource aSource,
                                                                     @NonNull @Nonempty final String sMimeType,
                                                                     @Nullable final String sDescription)
  {
    ValueEnforcer.notNull (aSource, "Source");
    final IHasInputStream aContent = aSource.getOriginalContent ();
    if (aContent == null)
    {
      LOGGER.warn ("The validation source " + aSource + " does not provide its original content");
      return null;
    }
    final String sFileName = aSource.hasSystemID () ? FilenameHelper.getWithoutPath (aSource.getSystemID ()) : null;
    return create (aContent, sFileName, sMimeType, sDescription);
  }
}
