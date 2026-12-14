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
package com.helger.phive.api.result.report;

import java.text.NumberFormat;
import java.time.Duration;
import java.util.List;
import java.util.Locale;

import com.helger.annotation.style.VisibleForTesting;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import com.helger.base.enforce.ValueEnforcer;
import com.helger.base.location.ILocation;
import com.helger.base.string.StringHelper;
import com.helger.collection.commons.CommonsArrayList;
import com.helger.collection.commons.ICommonsList;
import com.helger.datetime.format.PDTToString;
import com.helger.diagnostics.error.IError;
import com.helger.phive.api.artefact.IValidationArtefact;
import com.helger.phive.api.executorset.IValidationExecutorSet;
import com.helger.phive.api.result.ValidationResult;
import com.helger.phive.api.result.ValidationResultList;
import com.helger.phive.api.result.ValidationSourceDocument;
import com.helger.phive.api.result.ValidationSummary;
import com.helger.phive.api.result.label.EPhiveResultLabel;
import com.helger.phive.api.validity.EExtendedValidity;
import com.helger.text.locale.LocaleFormatter;

import static com.helger.phive.api.result.label.EPhiveResultLabel.HOUR_SUFFIX;
import static com.helger.phive.api.result.label.EPhiveResultLabel.MICROSECONDS_SUFFIX;
import static com.helger.phive.api.result.label.EPhiveResultLabel.MILLISECONDS_SUFFIX;
import static com.helger.phive.api.result.label.EPhiveResultLabel.MINUTE_SUFFIX;
import static com.helger.phive.api.result.label.EPhiveResultLabel.SECONDS_SUFFIX;

/**
 * The view model of a validation report, shared by the HTML and the PDF report. It contains all
 * texts already resolved, so that a renderer only maps it to its markup. Create it with
 * {@link #create(AbstractPhiveReportSettings, ValidationResultList)}.
 *
 * @param validatedAtText
 *        The formatted date and time of the validation. May not be <code>null</code>.
 * @param vendorName
 *        The vendor name. May be <code>null</code>.
 * @param vendorURL
 *        The vendor URL. May be <code>null</code>.
 * @param ves
 *        The VES. May be <code>null</code>.
 * @param sourceDocument
 *        The source document. May be <code>null</code>.
 * @param sourceDocumentSizeText
 *        The formatted size of the source document including the unit. May be <code>null</code>.
 * @param summary
 *        The summary. May not be <code>null</code>.
 * @param layers
 *        All validation layers. May not be <code>null</code>. An unmodifiable copy is stored.
 * @param sourceData
 *        The source data to show. May be <code>null</code>.
 * @param showFooter
 *        <code>true</code> to show the footer.
 * @author Philip Helger
 * @since 13.0.0
 */
public record PhiveReportModel (@NonNull String validatedAtText,
                                @Nullable String vendorName,
                                @Nullable String vendorURL,
                                @Nullable IValidationExecutorSet <?> ves,
                                @Nullable ValidationSourceDocument sourceDocument,
                                @Nullable String sourceDocumentSizeText,
                                @NonNull PhiveReportSummary summary,
                                @NonNull List <PhiveReportLayer> layers,
                                @Nullable String sourceData,
                                boolean showFooter)
{

  public static final Duration MINUTE_THRESHOLD = Duration.ofMinutes (1);

  public static final Duration SECOND_THRESHOLD = Duration.ofSeconds (1);

  public static final Duration MILLI_THRESHOLD = Duration.ofMillis (1);

  public PhiveReportModel
  {
    ValueEnforcer.notNull (validatedAtText, "ValidatedAtText");
    ValueEnforcer.notNull (summary, "Summary");
    layers = List.copyOf (layers);
  }

  /**
   * Get the location of an error as text.
   *
   * @param aError
   *        The error. May not be <code>null</code>.
   * @return <code>resource:line:column</code> with the available parts, or <code>null</code> if no
   *         location is present.
   */
  @Nullable
  public static String getLocationText (@NonNull final IError aError)
  {
    if (!aError.hasErrorLocation ())
      return null;

    final ILocation aLoc = aError.getErrorLocation ();
    final StringBuilder aSB = new StringBuilder ();
    if (aLoc.hasResourceID ())
      aSB.append (aLoc.getResourceID ());
    if (aLoc.hasLineNumber ())
    {
      if (aSB.length () > 0)
        aSB.append (':');
      aSB.append (aLoc.getLineNumber ());
      if (aLoc.hasColumnNumber ())
        aSB.append (':').append (aLoc.getColumnNumber ());
    }
    return aSB.isEmpty () ? null : aSB.toString ();
  }

  /**
   * @param eValidity
   *        The validity. May not be <code>null</code>.
   * @return The label of the validity. Never <code>null</code>.
   */
  @NonNull
  public static EPhiveResultLabel getValidityLabel (@NonNull final EExtendedValidity eValidity)
  {
    return switch (eValidity)
    {
      case SKIPPED -> EPhiveResultLabel.SKIPPED;
      case NOT_APPLICABLE -> EPhiveResultLabel.NOT_APPLICABLE;
      case VALID -> EPhiveResultLabel.SEVERITY_SUCCESS;
      case INVALID -> EPhiveResultLabel.SEVERITY_ERROR;
      case UNCLEAR -> EPhiveResultLabel.UNCLEAR;
    };
  }

  /**
   * Get a human readable representation of the provided duration. Depending on the magnitude the
   * duration is expressed in microseconds (&lt; 1 ms), milliseconds (&lt; 1 s), seconds with up
   * to 2 fraction digits (&lt; 1 min) or as a combination of hours, minutes and seconds.
   *
   * @param aDuration
   *        The duration to format. May not be <code>null</code>. Negative values are treated as 0.
   * @param aDisplayLocale
   *        The locale used for number formatting. May not be <code>null</code>.
   * @param sMillisSuffix
   *        The suffix to use for milliseconds (incl. leading space). May not be <code>null</code>.
   * @return The human readable text. Never <code>null</code>.
   * @since 13.0.0
   */
  @NonNull
  @VisibleForTesting
  static String _getDurationText (@NonNull final AbstractPhiveReportSettings <?> aSettings,
                                          @NonNull final Duration aDuration)
  {
    Locale aDisplayLocale = aSettings.getDisplayLocale();

    ValueEnforcer.notNull (aDuration, "Duration");
    ValueEnforcer.notNull (aDisplayLocale, "DisplayLocale");

    final Duration aDur = aDuration.isNegative () ? Duration.ZERO : aDuration;
    if (aDur.compareTo (MILLI_THRESHOLD) < 0)
      return LocaleFormatter.getFormatted (aDur.toNanos () / 1_000L, aDisplayLocale) + aSettings.getLabel(MICROSECONDS_SUFFIX);
    if (aDur.compareTo (SECOND_THRESHOLD) < 0)
      return LocaleFormatter.getFormatted (aDur.toMillis (), aDisplayLocale) + aSettings.getLabel(MILLISECONDS_SUFFIX);
    if (aDur.compareTo (MINUTE_THRESHOLD) < 0)
    {
      final NumberFormat aNF = NumberFormat.getNumberInstance (aDisplayLocale);
      aNF.setMinimumFractionDigits (0);
      aNF.setMaximumFractionDigits (2);
      return aNF.format (aDur.toMillis () / 1000d) + aSettings.getLabel(SECONDS_SUFFIX);
    }

    final long nHours = aDur.toHours ();
    final int nMinutes = aDur.toMinutesPart ();
    final int nSeconds = aDur.toSecondsPart ();
    final StringBuilder aSB = new StringBuilder ();
    if (nHours > 0)
      aSB.append (LocaleFormatter.getFormatted (nHours, aDisplayLocale)).append (aSettings.getLabel(HOUR_SUFFIX));
    if (nMinutes > 0 || nHours > 0)
    {
      if (aSB.length () > 0)
        aSB.append (' ');
      aSB.append (nMinutes).append (aSettings.getLabel(MINUTE_SUFFIX));
    }
    if (nSeconds > 0 || aSB.length () == 0)
      aSB.append (' ').append (nSeconds).append (aSettings.getLabel(SECONDS_SUFFIX));
    return aSB.toString ();
  }

  @NonNull
  private static PhiveReportLayer _createLayer (@NonNull final AbstractPhiveReportSettings <?> aSettings,
                                                @NonNull final ValidationResult aVR,
                                                final int nIndex)
  {
    final IValidationArtefact aVA = aVR.getValidationArtefact ();
    final EExtendedValidity eValidity = aVR.getValidity ();
    final boolean bExecuted = !eValidity.isSkipped () && !eValidity.isNotApplicable ();

    final ICommonsList <PhiveReportRow> aRows = new CommonsArrayList <> ();
    if (bExecuted)
      for (final IError aError : aVR.getErrorList ())
      {
        final EPhiveReportSeverity eSeverity = EPhiveReportSeverity.getFromErrorLevel (aError.getErrorLevel ());
        aRows.add (new PhiveReportRow (eSeverity,
                                       aSettings.getLabel (eSeverity.getLabel ()),
                                       aError.getErrorID (),
                                       aError.getErrorFieldName (),
                                       getLocationText (aError),
                                       aError.getErrorText (aSettings.getDisplayLocale ()),
                                       aSettings.getErrorTestExtractor () == null ? null
                                                                                  : aSettings.getErrorTestExtractor ()
                                                                                             .apply (aError,
                                                                                                     aSettings.getDisplayLocale ())));
      }

    return new PhiveReportLayer (nIndex,
                                 aVA.getValidationType ().getName (),
                                 aVA.getRuleResourcePath (),
                                 eValidity,
                                 aSettings.getLabel (getValidityLabel (eValidity)),
                                 _getDurationText (aSettings, aVR.getDuration ()),
                                 aRows.containsAny (x -> StringHelper.isNotEmpty (x.locationText ())),
                                 aRows.containsAny (x -> StringHelper.isNotEmpty (x.test ())),
                                 aRows);
  }

  /**
   * Create the view model.
   *
   * @param aSettings
   *        The report settings. May not be <code>null</code>.
   * @param aValidationResultList
   *        The validation results. May not be <code>null</code>.
   * @return The new view model. Never <code>null</code>.
   */
  @NonNull
  public static PhiveReportModel create (@NonNull final AbstractPhiveReportSettings <?> aSettings,
                                         @NonNull final ValidationResultList aValidationResultList)
  {
    ValueEnforcer.notNull (aSettings, "Settings");
    ValueEnforcer.notNull (aValidationResultList, "ValidationResultList");

    final ValidationSummary aSummary = ValidationSummary.create (aValidationResultList);
    final EExtendedValidity eOverallValidity = aValidationResultList.getOverallValidity ();
    final EPhiveReportSeverity eHighestSeverity = EPhiveReportSeverity.getFromErrorLevel (aSummary.getMostSevereErrorLevel ());
    final PhiveReportSummary aReportSummary = new PhiveReportSummary (eOverallValidity,
                                                                      aSettings.getLabel (getValidityLabel (eOverallValidity)),
                                                                      aSummary.isValidationInterrupted (),
                                                                      aSettings.getLabel (eHighestSeverity.getLabel ()),
                                                                      aSummary.getWarningCount (),
                                                                      aSummary.getErrorCount (),
                                                                      aValidationResultList.hasValidationDuration () ? _getDurationText (aSettings,
                                                                                                                                         aValidationResultList.getValidationDuration ())
                                                                                                                     : null);

    final ICommonsList <PhiveReportLayer> aLayers = new CommonsArrayList <> ();
    int nIndex = 0;
    for (final ValidationResult aVR : aValidationResultList)
      aLayers.add (_createLayer (aSettings, aVR, ++nIndex));

    final ValidationSourceDocument aSourceDocument = aSettings.getValidationSourceDocument ();
    return new PhiveReportModel (PDTToString.getAsString (aValidationResultList.getValidationDateTime (),
                                                          aSettings.getDisplayLocale ()),
                                 StringHelper.isEmpty (aSettings.getVendorName ()) ? null : aSettings.getVendorName (),
                                 StringHelper.isEmpty (aSettings.getVendorURL ()) ? null : aSettings.getVendorURL (),
                                 aSettings.getVES (),
                                 aSourceDocument,
                                 aSourceDocument == null ? null
                                                         : LocaleFormatter.getFormatted (aSourceDocument.getSize (),
                                                                                         aSettings.getDisplayLocale ()) +
                                                           aSettings.getLabel (EPhiveResultLabel.BYTES_SUFFIX),
                                 aReportSummary,
                                 aLayers,
                                 StringHelper.isEmpty (aSettings.getSourceData ()) ? null : aSettings.getSourceData (),
                                 aSettings.isShowFooter ());
  }
}
