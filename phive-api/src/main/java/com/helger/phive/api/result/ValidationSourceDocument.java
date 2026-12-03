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

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.annotation.Nonempty;
import com.helger.annotation.Nonnegative;
import com.helger.annotation.concurrent.Immutable;
import com.helger.annotation.style.ReturnsMutableObject;
import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.string.StringHelper;
import com.helger.base.tostring.ToStringGenerator;

/**
 * The validated source document of a validation report: the XML content, an optional file name and
 * an optional description. The size and the SHA-256 hash of the content are shown in the human
 * readable reports (HTML and PDF), and the PDF report may embed the content. The MIME type is always
 * {@link #MIME_TYPE}.
 *
 * @author Philip Helger
 * @since 13.0.0
 */
@Immutable
public final class ValidationSourceDocument
{
  /** The name of the digest algorithm used */
  public static final String DIGEST_ALGORITHM = "SHA-256";
  /** The MIME type of every source document */
  public static final String MIME_TYPE = "application/xml";

  private final byte [] m_aContent;
  private final String m_sFileName;
  private final String m_sDescription;
  private final String m_sSha256Hex;

  /**
   * Constructor. The SHA-256 hash of the content is calculated immediately. The content is not
   * copied for performance reasons and must not be modified afterwards.
   *
   * @param aContent
   *        The XML content of the source document. May not be <code>null</code>.
   * @param sFileName
   *        The optional file name of the source document. May be <code>null</code>.
   * @param sDescription
   *        The optional description of the source document. May be <code>null</code>.
   */
  public ValidationSourceDocument (final byte @NonNull [] aContent,
                                   @Nullable final String sFileName,
                                   @Nullable final String sDescription)
  {
    ValueEnforcer.notNull (aContent, "Content");
    m_aContent = aContent;
    m_sFileName = sFileName;
    m_sDescription = sDescription;
    m_sSha256Hex = getSha256Hex (aContent);
  }

  /**
   * @return The content of the source document. Never <code>null</code>. Must not be modified.
   */
  @ReturnsMutableObject
  public byte @NonNull [] getContent ()
  {
    return m_aContent;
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
    return m_aContent.length;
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

  @Override
  public String toString ()
  {
    return new ToStringGenerator (null).append ("ContentLength", m_aContent.length)
                                       .appendIfNotNull ("FileName", m_sFileName)
                                       .appendIfNotNull ("Description", m_sDescription)
                                       .append ("Sha256", m_sSha256Hex)
                                       .getToString ();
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
    try
    {
      return HexFormat.of ().formatHex (MessageDigest.getInstance (DIGEST_ALGORITHM).digest (aContent));
    }
    catch (final NoSuchAlgorithmException ex)
    {
      // SHA-256 must be supported by every Java platform
      throw new IllegalStateException ("Message digest " + DIGEST_ALGORITHM + " is not available", ex);
    }
  }
}
