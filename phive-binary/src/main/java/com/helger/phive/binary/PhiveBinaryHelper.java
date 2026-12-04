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
package com.helger.phive.binary;

import java.util.Locale;

import org.jspecify.annotations.Nullable;

import com.helger.annotation.concurrent.Immutable;
import com.helger.base.string.StringHelper;
import com.helger.mime.MimeType;
import com.helger.mime.parse.MimeTypeParser;

/**
 * Helper classes
 *
 * @author Philip Helger
 */
@Immutable
public final class PhiveBinaryHelper
{
  private PhiveBinaryHelper ()
  {}

  /**
   * Check if the provided file extension is valid or not. Valid file extensions are non-empty,
   * don't start with a dot and are all-lowercase.
   *
   * @param s
   *        The file extension to check. May be <code>null</code>.
   * @return <code>true</code> if it is valid, <code>false</code> if not.
   */
  public static boolean isValidFileExtension (@Nullable final String s)
  {
    return StringHelper.isNotEmpty (s) && s.charAt (0) != '.' && s.toLowerCase (Locale.ROOT).equals (s);
  }

  /**
   * Check if the provided MIME Type is valid or not. Valid MIME Types are non-empty, are
   * all-lowercase and contain no parameters.
   *
   * @param s
   *        The MIME type to check. May be <code>null</code>.
   * @return <code>true</code> if it is valid, <code>false</code> if not.
   */
  public static boolean isValidMimeType (@Nullable final String s)
  {
    if (StringHelper.isNotEmpty (s) && s.toLowerCase (Locale.ROOT).equals (s))
    {
      final MimeType aMimeType = MimeTypeParser.safeParseMimeType (s);
      if (aMimeType != null)
        return !aMimeType.hasAnyParameters ();
    }
    return false;
  }

  /**
   * Get the file extension in the form that is used for registration and lookup: surrounding
   * whitespace and one leading dot are removed and it is converted to lowercase.
   *
   * @param s
   *        The file extension to unify, e.g. <code>".PDF"</code>. May be <code>null</code>.
   * @return The unified file extension (e.g. <code>"pdf"</code>) or <code>null</code> if it is
   *         empty or not a valid file extension.
   * @since 13.0.2
   */
  @Nullable
  public static String getUnifiedFileExtension (@Nullable final String s)
  {
    if (s == null)
      return null;

    String ret = s.trim ();
    if (ret.startsWith ("."))
      ret = ret.substring (1);
    ret = ret.toLowerCase (Locale.ROOT);
    return isValidFileExtension (ret) ? ret : null;
  }

  /**
   * Get the MIME type in the form that is used for registration and lookup: surrounding whitespace
   * and all parameters are removed and it is converted to lowercase.
   *
   * @param s
   *        The MIME type to unify, e.g. <code>"Text/XML; charset=UTF-8"</code>. May be
   *        <code>null</code>.
   * @return The unified MIME type (e.g. <code>"text/xml"</code>) or <code>null</code> if it is
   *         empty or cannot be parsed.
   * @since 13.0.2
   */
  @Nullable
  public static String getUnifiedMimeType (@Nullable final String s)
  {
    if (StringHelper.isEmpty (s))
      return null;

    final MimeType aMimeType = MimeTypeParser.safeParseMimeType (s.trim ());
    if (aMimeType == null)
      return null;

    final String ret = aMimeType.getAsStringWithoutParameters ().toLowerCase (Locale.ROOT);
    return isValidMimeType (ret) ? ret : null;
  }
}
