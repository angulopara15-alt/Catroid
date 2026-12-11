/*
 * Catroid: An on-device visual programming system for Android devices
 * Copyright (C) 2010-2025 The Catrobat Team
 * (<http://developer.catrobat.org/credits>)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as
 * published by the Free Software Foundation, either version 3 of the
 * License, or (at your option) any later version.
 *
 * An additional term exception under section 7 of the GNU Affero
 * General Public License, version 3, is available at
 * http://developer.catrobat.org/license_additional_term
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package org.catrobat.catroid.ui;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.Log;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.catrobat.catroid.R;
import org.catrobat.catroid.io.StorageOperations;
import org.catrobat.catroid.utils.ToastUtil;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;

import androidx.appcompat.app.AlertDialog;

/** Cuts a sprite sheet into a grid and saves every frame as its own PNG file. */
public final class SpriteSheetImporter {

	private static final String TAG = SpriteSheetImporter.class.getSimpleName();
	private static final int MAX_SHEET_SIDE = 8192;
	private static final int MAX_FRAMES = 256;

	public interface OnFramesCreatedListener {
		void onFramesCreated(List<String> names, List<File> files);
	}

	private SpriteSheetImporter() {
		throw new AssertionError();
	}

	public static void show(Activity activity, Uri sheetUri, File imageDirectory,
			OnFramesCreatedListener listener) {
		Bitmap sheet = loadSheet(activity, sheetUri);
		if (sheet == null) {
			ToastUtil.showError(activity, R.string.sprite_sheet_error);
			return;
		}

		int padding = Math.round(20 * activity.getResources().getDisplayMetrics().density);
		LinearLayout layout = new LinearLayout(activity);
		layout.setOrientation(LinearLayout.VERTICAL);
		layout.setPadding(padding, padding, padding, 0);

		ImageView preview = new ImageView(activity);
		preview.setImageBitmap(sheet);
		preview.setAdjustViewBounds(true);
		preview.setMaxHeight(padding * 10);
		layout.addView(preview);

		EditText rows = addNumberInput(activity, layout, R.string.sprite_sheet_rows);
		EditText columns = addNumberInput(activity, layout, R.string.sprite_sheet_columns);

		CheckBox skipEmpty = new CheckBox(activity);
		skipEmpty.setText(R.string.sprite_sheet_skip_empty);
		skipEmpty.setChecked(true);
		layout.addView(skipEmpty);

		TextView info = new TextView(activity);
		layout.addView(info);

		TextWatcher watcher = new TextWatcher() {
			@Override
			public void beforeTextChanged(CharSequence s, int start, int count, int after) {
			}

			@Override
			public void onTextChanged(CharSequence s, int start, int before, int count) {
			}

			@Override
			public void afterTextChanged(Editable s) {
				int r = readNumber(rows);
				int c = readNumber(columns);
				if (isValidGrid(sheet, r, c)) {
					info.setText(activity.getString(R.string.sprite_sheet_cell_info,
							sheet.getWidth() / c, sheet.getHeight() / r, r * c));
				} else {
					info.setText(R.string.sprite_sheet_invalid_grid);
				}
			}
		};
		rows.addTextChangedListener(watcher);
		columns.addTextChangedListener(watcher);
		rows.setText("1");
		columns.setText("4");

		ScrollView scrollView = new ScrollView(activity);
		scrollView.addView(layout);

		AlertDialog dialog = new AlertDialog.Builder(activity)
				.setTitle(R.string.sprite_sheet_title)
				.setView(scrollView)
				.setPositiveButton(R.string.sprite_sheet_cut, null)
				.setNegativeButton(R.string.cancel, null)
				.create();
		dialog.show();

		// Set after show() so that an invalid grid does not close the dialog.
		dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
			int r = readNumber(rows);
			int c = readNumber(columns);
			if (!isValidGrid(sheet, r, c)) {
				ToastUtil.showError(activity, R.string.sprite_sheet_invalid_grid);
				return;
			}
			String sheetName = StorageOperations.getSanitizedFileName(
					StorageOperations.resolveFileName(activity.getContentResolver(), sheetUri));
			cut(activity, sheet, r, c, skipEmpty.isChecked(), sheetName, imageDirectory, listener);
			dialog.dismiss();
		});
	}

	private static void cut(Activity activity, Bitmap sheet, int rows, int columns, boolean skipEmpty,
			String sheetName, File imageDirectory, OnFramesCreatedListener listener) {
		List<String> names = new ArrayList<>();
		List<File> files = new ArrayList<>();
		int width = sheet.getWidth() / columns;
		int height = sheet.getHeight() / rows;

		try {
			for (int row = 0; row < rows; row++) {
				for (int column = 0; column < columns; column++) {
					Bitmap frame = Bitmap.createBitmap(sheet, column * width, row * height, width, height);
					if (!skipEmpty || !isEmpty(frame)) {
						String name = sheetName + "_" + (files.size() + 1);
						File file = StorageOperations.getUniqueFile(name + ".png", imageDirectory);
						StorageOperations.compressBitmapToPng(frame, file);
						names.add(name);
						files.add(file);
					}
				}
			}
		} catch (IOException | RuntimeException e) {
			Log.e(TAG, Log.getStackTraceString(e));
			ToastUtil.showError(activity, R.string.sprite_sheet_error);
		}
		listener.onFramesCreated(names, files);
	}

	private static Bitmap loadSheet(Activity activity, Uri uri) {
		try {
			BitmapFactory.Options options = new BitmapFactory.Options();
			options.inJustDecodeBounds = true;
			try (InputStream stream = activity.getContentResolver().openInputStream(uri)) {
				BitmapFactory.decodeStream(stream, null, options);
			}
			options.inSampleSize = 1;
			while (Math.max(options.outWidth, options.outHeight) / options.inSampleSize > MAX_SHEET_SIDE) {
				options.inSampleSize *= 2;
			}
			options.inJustDecodeBounds = false;
			try (InputStream stream = activity.getContentResolver().openInputStream(uri)) {
				return BitmapFactory.decodeStream(stream, null, options);
			}
		} catch (IOException | RuntimeException | OutOfMemoryError e) {
			Log.e(TAG, Log.getStackTraceString(e));
			return null;
		}
	}

	private static EditText addNumberInput(Activity activity, LinearLayout layout, int labelId) {
		TextView label = new TextView(activity);
		label.setText(labelId);
		layout.addView(label);

		EditText input = new EditText(activity);
		input.setInputType(InputType.TYPE_CLASS_NUMBER);
		layout.addView(input);
		return input;
	}

	private static int readNumber(EditText input) {
		try {
			return Integer.parseInt(input.getText().toString());
		} catch (NumberFormatException e) {
			return 0;
		}
	}

	private static boolean isValidGrid(Bitmap sheet, int rows, int columns) {
		return rows > 0 && columns > 0 && rows <= sheet.getHeight() && columns <= sheet.getWidth()
				&& (long) rows * columns <= MAX_FRAMES;
	}

	private static boolean isEmpty(Bitmap frame) {
		int[] line = new int[frame.getWidth()];
		for (int y = 0; y < frame.getHeight(); y++) {
			frame.getPixels(line, 0, frame.getWidth(), 0, y, frame.getWidth(), 1);
			for (int pixel : line) {
				if ((pixel >>> 24) != 0) {
					return false;
				}
			}
		}
		return true;
	}
}
