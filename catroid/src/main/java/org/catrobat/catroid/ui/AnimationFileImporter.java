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
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Movie;
import android.net.Uri;
import android.util.Log;

import org.catrobat.catroid.io.StorageOperations;
import org.catrobat.catroid.utils.ToastUtil;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Imports an animation from a single file and saves every frame as its own image file.
 * Supports animated GIF files and ZIP files that contain images (frames sorted by name).
 */
@SuppressWarnings("deprecation")
public final class AnimationFileImporter {

	private static final String TAG = AnimationFileImporter.class.getSimpleName();
	private static final int MAX_FRAMES = 256;
	private static final int MAX_ENTRY_BYTES = 30 * 1024 * 1024;
	private static final int MAX_GIF_BYTES = 40 * 1024 * 1024;
	private static final int MAX_FRAME_SIDE = 2048;
	private static final int GIF_SAMPLE_STEP_MS = 20;

	private AnimationFileImporter() {
		throw new AssertionError();
	}

	public static void importFile(Activity activity, Uri uri, File imageDirectory,
			SpriteSheetImporter.OnFramesCreatedListener listener) {
		String fileName = StorageOperations.resolveFileName(activity.getContentResolver(), uri);
		String type = activity.getContentResolver().getType(uri);
		String lowerName = fileName == null ? "" : fileName.toLowerCase(Locale.ROOT);

		boolean isZip = lowerName.endsWith(".zip") || "application/zip".equals(type)
				|| "application/x-zip-compressed".equals(type);
		boolean isGif = lowerName.endsWith(".gif") || "image/gif".equals(type);

		if (!isZip && !isGif) {
			ToastUtil.showError(activity, "Elige un archivo .gif o .zip");
			return;
		}

		String baseName = fileName == null ? "animacion" : StorageOperations.getSanitizedFileName(fileName);
		ToastUtil.showSuccess(activity, "Importando animación...");

		List<String> names = new ArrayList<>();
		List<File> files = new ArrayList<>();

		new Thread(() -> {
			String error = null;
			try {
				if (isZip) {
					readZip(activity, uri, imageDirectory, names, files);
				} else {
					readGif(activity, uri, baseName, imageDirectory, names, files);
				}
			} catch (IOException | RuntimeException | OutOfMemoryError e) {
				Log.e(TAG, Log.getStackTraceString(e));
				error = "No se pudo importar la animación";
			}

			final String finalError = error;
			activity.runOnUiThread(() -> {
				if (names.isEmpty()) {
					ToastUtil.showError(activity, finalError != null ? finalError
							: "No se encontraron imágenes");
					return;
				}
				if (finalError != null) {
					ToastUtil.showError(activity, finalError + " (se importaron " + names.size() + ")");
				}
				listener.onFramesCreated(names, files);
			});
		}, "AnimationFileImporter").start();
	}

	private static void readZip(Activity activity, Uri uri, File imageDirectory,
			List<String> names, List<File> files) throws IOException {
		List<String> entryNames = new ArrayList<>();
		List<File> entryFiles = new ArrayList<>();

		try (InputStream raw = activity.getContentResolver().openInputStream(uri)) {
			if (raw == null) {
				throw new IOException("No se pudo abrir el archivo");
			}
			ZipInputStream zip = new ZipInputStream(raw);
			ZipEntry entry;
			while ((entry = zip.getNextEntry()) != null && entryFiles.size() < MAX_FRAMES) {
				if (entry.isDirectory()) {
					continue;
				}
				String entryName = entry.getName();
				int slash = Math.max(entryName.lastIndexOf('/'), entryName.lastIndexOf('\\'));
				String shortName = entryName.substring(slash + 1);
				if (entryName.startsWith("__MACOSX") || shortName.startsWith(".")
						|| !hasImageExtension(shortName)) {
					continue;
				}

				// Only the plain file name is used, never the path inside the zip.
				String safeName = shortName.replaceAll("[^\\p{L}\\p{N}._ -]", "_");
				File file = StorageOperations.getUniqueFile(safeName, imageDirectory);
				if (!copyLimited(zip, file)) {
					file.delete();
					continue;
				}
				if (!isDecodableImage(file)) {
					file.delete();
					continue;
				}
				entryNames.add(StorageOperations.getSanitizedFileName(file.getName()));
				entryFiles.add(file);
			}
		}

		List<Integer> order = new ArrayList<>();
		for (int i = 0; i < entryNames.size(); i++) {
			order.add(i);
		}
		order.sort((a, b) -> compareNamesNaturally(entryNames.get(a), entryNames.get(b)));
		for (int index : order) {
			names.add(entryNames.get(index));
			files.add(entryFiles.get(index));
		}
	}

	private static void readGif(Activity activity, Uri uri, String baseName, File imageDirectory,
			List<String> names, List<File> files) throws IOException {
		byte[] data;
		try (InputStream in = activity.getContentResolver().openInputStream(uri)) {
			if (in == null) {
				throw new IOException("No se pudo abrir el archivo");
			}
			data = readAll(in, MAX_GIF_BYTES);
		}

		Movie movie = Movie.decodeByteArray(data, 0, data.length);
		if (movie == null || movie.width() <= 0 || movie.height() <= 0) {
			throw new IOException("GIF no válido");
		}

		int width = movie.width();
		int height = movie.height();
		float scale = Math.min(1f, (float) MAX_FRAME_SIDE / Math.max(width, height));
		int outWidth = Math.max(1, Math.round(width * scale));
		int outHeight = Math.max(1, Math.round(height * scale));

		Bitmap work = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888);
		Canvas canvas = new Canvas(work);
		Bitmap previous = null;

		try {
			int duration = movie.duration();
			int lastTime = duration <= 0 ? 0 : duration - 1;
			for (int time = 0; time <= lastTime && files.size() < MAX_FRAMES; time += GIF_SAMPLE_STEP_MS) {
				movie.setTime(time);
				work.eraseColor(Color.TRANSPARENT);
				canvas.save();
				canvas.scale(scale, scale);
				movie.draw(canvas, 0, 0);
				canvas.restore();

				// A GIF frame usually lasts longer than one sample, so repeated frames are skipped.
				if (previous != null && previous.sameAs(work)) {
					continue;
				}

				String name = baseName + "_" + (files.size() + 1);
				File file = StorageOperations.getUniqueFile(name + ".png", imageDirectory);
				StorageOperations.compressBitmapToPng(work, file);
				names.add(name);
				files.add(file);

				if (previous != null) {
					previous.recycle();
				}
				previous = work.copy(Bitmap.Config.ARGB_8888, false);
			}
		} finally {
			if (previous != null) {
				previous.recycle();
			}
			work.recycle();
		}
	}

	private static boolean hasImageExtension(String name) {
		String lower = name.toLowerCase(Locale.ROOT);
		return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg")
				|| lower.endsWith(".webp") || lower.endsWith(".bmp");
	}

	private static boolean isDecodableImage(File file) {
		BitmapFactory.Options options = new BitmapFactory.Options();
		options.inJustDecodeBounds = true;
		BitmapFactory.decodeFile(file.getAbsolutePath(), options);
		return options.outWidth > 0 && options.outHeight > 0;
	}

	/** Copies the current zip entry to the file. Returns false when the entry is too large. */
	private static boolean copyLimited(InputStream in, File destination) throws IOException {
		byte[] buffer = new byte[16 * 1024];
		long total = 0;
		try (OutputStream out = new FileOutputStream(destination)) {
			int read;
			while ((read = in.read(buffer)) != -1) {
				total += read;
				if (total > MAX_ENTRY_BYTES) {
					return false;
				}
				out.write(buffer, 0, read);
			}
		}
		return true;
	}

	private static byte[] readAll(InputStream in, int maxBytes) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		byte[] buffer = new byte[16 * 1024];
		int read;
		while ((read = in.read(buffer)) != -1) {
			if (out.size() + read > maxBytes) {
				throw new IOException("Archivo demasiado grande");
			}
			out.write(buffer, 0, read);
		}
		return out.toByteArray();
	}

	// Orders names so that run2 comes before run10.
	private static int compareNamesNaturally(String first, String second) {
		int i = 0;
		int j = 0;
		while (i < first.length() && j < second.length()) {
			char a = first.charAt(i);
			char b = second.charAt(j);
			if (Character.isDigit(a) && Character.isDigit(b)) {
				int startA = i;
				int startB = j;
				while (i < first.length() && Character.isDigit(first.charAt(i))) {
					i++;
				}
				while (j < second.length() && Character.isDigit(second.charAt(j))) {
					j++;
				}
				String numberA = first.substring(startA, i).replaceFirst("^0+(?=.)", "");
				String numberB = second.substring(startB, j).replaceFirst("^0+(?=.)", "");
				if (numberA.length() != numberB.length()) {
					return numberA.length() - numberB.length();
				}
				int result = numberA.compareTo(numberB);
				if (result != 0) {
					return result;
				}
			} else {
				int result = Character.toLowerCase(a) - Character.toLowerCase(b);
				if (result != 0) {
					return result;
				}
				i++;
				j++;
			}
		}
		return (first.length() - i) - (second.length() - j);
	}
}
