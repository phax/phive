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
 * File format descriptor for JPG/JPEG
 *
 * @author Philip Helger
 */
@NotThreadSafe
public class FileFormatDescriptorJPG extends AbstractFileFormatDescriptor
{
  public static final String NAME = "JPEG image";
  /** The SOI marker followed by the start of the next marker */
  private static final byte [] MIME_ID_JPG = { (byte) 0xff, (byte) 0xd8, (byte) 0xff };

  @NonNull
  private static Map <EPhiveContentValidationMode, IPhiveContentValidator> _getContentValidators ()
  {
    final Map <EPhiveContentValidationMode, IPhiveContentValidator> ret = new CommonsHashMap <> ();
    ret.put (EPhiveContentValidationMode.LEADING_BYTES, new LeadingBytesContentValidator (MIME_ID_JPG));
    ret.put (EPhiveContentValidationMode.FULL_PARSE, new ImageContentValidator ("jpeg"));
    return ret;
  }

  public FileFormatDescriptorJPG ()
  {
    super (NAME,
           "JPEG",
           new CommonsArrayList <> ("jpg", "jpeg"),
           new CommonsArrayList <> (CMimeType.IMAGE_JPG.getAsString ()),
           _getContentValidators ());
  }
}
