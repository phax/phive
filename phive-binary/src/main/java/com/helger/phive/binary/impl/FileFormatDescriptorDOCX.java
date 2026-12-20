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

import java.util.Map;

import org.jspecify.annotations.NonNull;

import com.helger.annotation.concurrent.NotThreadSafe;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.CommonsHashMap;
import com.helger.mime.CMimeType;
import com.helger.phive.binary.AbstractFileFormatDescriptor;
import com.helger.phive.binary.EPhiveContentValidationMode;
import com.helger.phive.binary.IPhiveContentValidator;
import com.helger.phive.binary.validator.LeadingBytesContentValidator;
import com.helger.phive.binary.validator.OOXMLContentValidator;

/**
 * File format descriptor for Word DOCX files (Office Open XML WordprocessingML).
 * <ul>
 * <li>{@link EPhiveContentValidationMode#LEADING_BYTES} only checks the ZIP header and therefore
 * accepts any ZIP archive (e.g. also an Excel XLSX).</li>
 * <li>{@link EPhiveContentValidationMode#FULL_PARSE} walks the ZIP archive and checks that its
 * <code>[Content_Types].xml</code> declares the WordprocessingML document content type.</li>
 * </ul>
 *
 * @author Philip Helger
 * @since 13.0.2
 */
@NotThreadSafe
public class FileFormatDescriptorDOCX extends AbstractFileFormatDescriptor
{
  public static final String NAME = "Word Document";
  private static final byte [] MIME_ID_ZIP = { 0x50, 0x4b, 0x03, 0x04 };

  @NonNull
  private static Map <EPhiveContentValidationMode, IPhiveContentValidator> _getContentValidators ()
  {
    final Map <EPhiveContentValidationMode, IPhiveContentValidator> ret = new CommonsHashMap <> ();
    ret.put (EPhiveContentValidationMode.LEADING_BYTES, new LeadingBytesContentValidator (MIME_ID_ZIP));
    ret.put (EPhiveContentValidationMode.FULL_PARSE,
             new OOXMLContentValidator (OOXMLContentValidator.CONTENT_TYPE_WORDPROCESSINGML_DOCUMENT));
    return ret;
  }

  public FileFormatDescriptorDOCX ()
  {
    super (NAME,
           "DOCX",
           new CommonsArrayList <> ("docx"),
           new CommonsArrayList <> (CMimeType.APPLICATION_MS_WORD_2007.getAsString ()),
           _getContentValidators ());
  }
}
