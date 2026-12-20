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
import com.helger.phive.binary.validator.ImageContentValidator;
import com.helger.phive.binary.validator.LeadingBytesContentValidator;

/**
 * File format descriptor for GIF
 *
 * @author Philip Helger
 */
@NotThreadSafe
public class FileFormatDescriptorGIF extends AbstractFileFormatDescriptor
{
  public static final String NAME = "Graphics Interchange Format";
  private static final byte [] MIME_ID_GIF87A = { 'G', 'I', 'F', '8', '7', 'a' };
  private static final byte [] MIME_ID_GIF89A = { 'G', 'I', 'F', '8', '9', 'a' };

  @NonNull
  private static Map <EPhiveContentValidationMode, IPhiveContentValidator> _getContentValidators ()
  {
    final Map <EPhiveContentValidationMode, IPhiveContentValidator> ret = new CommonsHashMap <> ();
    ret.put (EPhiveContentValidationMode.LEADING_BYTES,
             new LeadingBytesContentValidator (MIME_ID_GIF87A, MIME_ID_GIF89A));
    ret.put (EPhiveContentValidationMode.FULL_PARSE, new ImageContentValidator ("gif"));
    return ret;
  }

  public FileFormatDescriptorGIF ()
  {
    super (NAME,
           "GIF",
           new CommonsArrayList <> ("gif"),
           new CommonsArrayList <> (CMimeType.IMAGE_GIF.getAsString ()),
           _getContentValidators ());
  }
}
