package org.marelias.contacts.utils;

import static android.text.TextUtils.isEmpty;

import java.text.Normalizer;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.regex.Pattern;

/**
 * Created by sultanm on 7/30/17.
 */

public class Common {
    public static final Pattern NON_ASCII_REGEX_MATCHER = Pattern.compile("[^\\p{ASCII}]");
    public static final NumberFormat twoDigitFormat = NumberFormat.getInstance();


    public static String replaceAccentedCharactersWithEnglish(String string) {
        if (string == null) return "";
        String normalizedString = Normalizer.normalize(string, Normalizer.Form.NFD);
        return NON_ASCII_REGEX_MATCHER.matcher(normalizedString).replaceAll("");
    }

    public static String getDurationInMinsAndSecs(int duration) {
        twoDigitFormat.setMinimumIntegerDigits(2);
        return twoDigitFormat.format(duration / 60) + ":" + twoDigitFormat.format(duration % 60);
    }

    public static <K, V> V getOrDefault(Map<K, V> map, K key, V defaultValue) {
        V v = map.get(key);
        return (v == null) ? defaultValue : v;
    }

    public static <T> List<T> mapIndexes(int count, TimesFunction<T> timesFunction) {
        ArrayList<T> list = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            list.add(timesFunction.apply(i));
        }
        return list;
    }

    public static void forEachIndex(int count, ForEachIndexFunction function) {
        forEachIndex(0, count, function);
    }

    public static void forEachIndex(int start, int end, ForEachIndexFunction function) {
        for (int i = start; i < end; i++) {
            function.apply(i);
        }
    }

    public static boolean forEachIndexUntilFalseElseEndWithTrue(int count, ForEachIndexUntilFalseFunction function) {
        for (int i = 0; i < count; i++) {
            if (!function.apply(i))
                return false;
        }
        return true;
    }

    public static <T> int findIndexOrDefault(List<T> listOfItems, T item, int defaultIndex) {
        int indexOfItem = listOfItems.indexOf(item);
        return indexOfItem == -1 ? defaultIndex : indexOfItem;
    }

    public static <J> List<List> mapMultiple(List<J> items, Function<J, ?>... functions) {
        int size = items.size();
        List<List> finalList = mapIndexes(functions.length, index -> new ArrayList<>(size));
        forEachIndexed(items, (index, item) -> finalList.get(index).add(functions[index].apply(item)));
        return finalList;
    }

    public static <F, T> List<T> map(Iterable<F> iterable, Function<F, T> function) {
        ArrayList<T> list = new ArrayList<>(0);
        for (F item : iterable) {
            list.add(function.apply(item));
        }
        return list;
    }

    public static void forEach(int[] integers, Consumer<Integer> consumer) {
        for (int i : integers) {
            consumer.accept(i);
        }
    }

    public static <T> void forEach(Iterable<T> items, Consumer<T> consumer) {
        if (items == null) return;
        for (T item : items) {
            consumer.accept(item);
        }
    }

    public static <T> void forEachIndexed(List<T> items, IndexedConsumer<T> consumer) {
        if (items == null) return;
        for (int i = 0; i < items.size(); i++) {
            consumer.accept(i, items.get(i));
        }
    }

    public static <T, R> List<R> map(T[] array, Function<T, R> function) {
        ArrayList<R> list = new ArrayList<>(0);
        for (T item : array) {
            list.add(function.apply(item));
        }
        return list;
    }

    public static <T> List<T> filter(Iterable<T> items, Predicate<T> predicate) {
        ArrayList<T> result = new ArrayList<>();
        if (items == null) return result;
        for (T item : items) {
            if (predicate.test(item)) result.add(item);
        }
        return result;
    }

    public static <T> List<T> reject(Iterable<T> items, Predicate<T> predicate) {
        return filter(items, item -> !predicate.test(item));
    }

    public static <T> List<T> filterIndexed(List<T> items, IndexedPredicate<T> predicate) {
        ArrayList<T> result = new ArrayList<>();
        if (items == null) return result;
        for (int i = 0; i < items.size(); i++) {
            T item = items.get(i);
            if (predicate.test(i, item)) result.add(item);
        }
        return result;
    }

    public static <T> boolean any(Iterable<T> items, Predicate<T> predicate) {
        if (items == null) return false;
        for (T item : items) {
            if (predicate.test(item)) return true;
        }
        return false;
    }

    public static <T> T firstOrNull(List<T> list) {
        return list == null || list.isEmpty() ? null : list.get(0);
    }

    public static <T> T first(Iterable<T> items) {
        if (items == null) throw new IllegalArgumentException("Cannot get first item of null");
        for (T item : items) return item;
        throw new IllegalArgumentException("Cannot get first item of empty collection");
    }

    public static boolean isNullOrEmpty(Collection<?> collection) {
        return collection == null || collection.isEmpty();
    }

    public static boolean isNull(Object object) {
        return object == null;
    }

    public static <T> List<T> copyOf(Collection<T> collection) {
        return collection == null ? new ArrayList<>() : new ArrayList<>(collection);
    }

    public static <T> List<T> concat(Collection<T> first, Collection<T> second) {
        ArrayList<T> result = new ArrayList<>();
        if (first != null) result.addAll(first);
        if (second != null) result.addAll(second);
        return result;
    }

    public static String join(Iterable<?> items, String separator) {
        if (items == null) return "";
        StringBuilder builder = new StringBuilder();
        boolean first = true;
        for (Object item : items) {
            if (!first) builder.append(separator);
            builder.append(item);
            first = false;
        }
        return builder.toString();
    }

    public static <T> int findIndex(List<T> items, Predicate<T> predicate) {
        if (items == null) return -1;
        for (int i = 0; i < items.size(); i++) {
            if (predicate.test(items.get(i))) return i;
        }
        return -1;
    }

    public static <T> T findOrNull(Iterable<T> items, Predicate<T> predicate) {
        if (items == null) return null;
        for (T item : items) {
            if (predicate.test(item)) return item;
        }
        return null;
    }

    public static <T> List<T> flatten(Iterable<? extends Iterable<T>> nested) {
        ArrayList<T> result = new ArrayList<>();
        if (nested == null) return result;
        for (Iterable<T> inner : nested) {
            if (inner == null) continue;
            for (T item : inner) result.add(item);
        }
        return result;
    }

    public static <T, A> A reduce(Iterable<T> items, ReduceFunction<T, A> reducer, A initialValue) {
        A accumulator = initialValue;
        if (items == null) return accumulator;
        for (T item : items) {
            accumulator = reducer.apply(accumulator, item);
        }
        return accumulator;
    }

    public static <T, K extends Comparable<? super K>> List<T> sortBy(Collection<T> items, Function<T, K> keyExtractor) {
        List<T> sorted = copyOf(items);
        Collections.sort(sorted, (first, second) -> {
            K firstKey = keyExtractor.apply(first);
            K secondKey = keyExtractor.apply(second);
            if (firstKey == null && secondKey == null) return 0;
            if (firstKey == null) return 1;
            if (secondKey == null) return -1;
            return firstKey.compareTo(secondKey);
        });
        return sorted;
    }

    public static <K, V> Map<V, K> invert(Map<K, V> map) {
        Map<V, K> inverted = new HashMap<>();
        if (map == null) return inverted;
        for (Map.Entry<K, V> entry : map.entrySet()) {
            inverted.put(entry.getValue(), entry.getKey());
        }
        return inverted;
    }

    public interface TimesFunction<T> {
        T apply(int index);
    }

    public interface ForEachIndexFunction {
        void apply(int index);
    }

    public interface ForEachIndexUntilFalseFunction {
        boolean apply(int index);
    }

    public interface IndexedConsumer<T> {
        void accept(int index, T item);
    }

    public interface IndexedPredicate<T> {
        boolean test(int index, T item);
    }

    public interface ReduceFunction<T, A> {
        A apply(A accumulator, T item);
    }

    public static boolean hasItBeen(int offset, int timeUnit, long since) {
        return getCalendarInstanceAt(since).before(getCalendarOffset(-offset, timeUnit));
    }

    public static Calendar getCalendarInstanceAt(long timestamp) {
        Calendar instance = Calendar.getInstance();
        instance.setTime(new Date(timestamp));
        return instance;
    }

    public static Calendar getCalendarInstanceAt(int year, int month, int date) {
        Calendar instance = Calendar.getInstance();
        instance.set(year, month, date);
        return instance;
    }

    public static Calendar getCalendarOffset(int offset, int timeUnit) {
        Calendar instance = Calendar.getInstance();
        instance.add(timeUnit, offset);
        return instance;
    }

    public static Calendar getCalendarOffset(int offset, int timeUnit, Date date) {
        Calendar instance = Calendar.getInstance();
        instance.setTime(date);
        instance.add(timeUnit, offset);
        return instance;
    }

    public static String getEmptyStringIfNull(String string) {
        return string == null ? "" : string;
    }

    public static <T> T checkNotNull(T object) throws Exception {
        if (object == null) throw new Exception("Found a null");
        return object;
    }

    public static List<String> getPartsThatAreNotPresentCaseInSensitive(String stringToBeSearchedIn, String stringPartsToBeSearchedFor) {
        final String stringToBeSearchedInLowerCase = stringToBeSearchedIn.toLowerCase();
        return reject(
            java.util.Arrays.asList(getEmptyStringIfNull(stringPartsToBeSearchedFor).split(" ")),
            partOfString -> stringToBeSearchedInLowerCase.contains(partOfString.toLowerCase())
        );
    }

    public static String appendNewLineIfNotEmpty(String text) {
        return isEmpty(text) ? "" : text + "\n";
    }

    public static String removeSpacesIfAny(String text) {
        return text.replaceAll(" ", "");
    }

    public static <T> void safeExec(Supplier<T> stuff, Consumer<T> onSuccess, Consumer<Exception> onFailure) {
        try{
            onSuccess.accept(stuff.get());
        }
        catch (Exception e){
            onFailure.accept(e);
        }
    }

    public static void safeExec(Runnable runnable, Consumer<Exception> onFailure) {
        try{
            runnable.run();
        }
        catch (Exception e){
            onFailure.accept(e);
        }
    }

    public interface Supplier<T> {
        T get() throws Exception;
    }
}
