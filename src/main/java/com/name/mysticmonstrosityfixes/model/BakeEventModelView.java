package com.name.mysticmonstrosityfixes.model;

import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;

import java.util.AbstractSet;
import java.util.Collection;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

public final class BakeEventModelView {
    private BakeEventModelView() {
    }

    public static Set<ModelResourceLocation> keySet(Map<ModelResourceLocation, BakedModel> registry,
                                                    Set<ModelResourceLocation> locations) {
        return new AbstractSet<>() {
            @Override
            public Iterator<ModelResourceLocation> iterator() {
                return locations.iterator();
            }

            @Override
            public int size() {
                return locations.size();
            }

            @Override
            public boolean isEmpty() {
                return locations.isEmpty();
            }

            @Override
            public boolean contains(Object object) {
                return registry.containsKey(object);
            }
        };
    }

    public static Set<Map.Entry<ModelResourceLocation, BakedModel>> entrySet(
            Map<ModelResourceLocation, BakedModel> registry, Set<ModelResourceLocation> locations
    ) {
        return new AbstractSet<>() {
            @Override
            public Iterator<Map.Entry<ModelResourceLocation, BakedModel>> iterator() {
                Iterator<ModelResourceLocation> iterator = locations.iterator();
                return new Iterator<>() {
                    @Override
                    public boolean hasNext() {
                        return iterator.hasNext();
                    }

                    @Override
                    public Map.Entry<ModelResourceLocation, BakedModel> next() {
                        return new ViewEntry(registry, iterator.next());
                    }
                };
            }

            @Override
            public int size() {
                return locations.size();
            }

            @Override
            public boolean isEmpty() {
                return locations.isEmpty();
            }

            @Override
            public boolean contains(Object object) {
                return object instanceof Map.Entry<?, ?> entry && registry.containsKey(entry.getKey());
            }

            @Override
            public boolean removeAll(Collection<?> collection) {
                throw new UnsupportedOperationException();
            }
        };
    }

    private static final class ViewEntry implements Map.Entry<ModelResourceLocation, BakedModel> {
        private final Map<ModelResourceLocation, BakedModel> registry;
        private final ModelResourceLocation location;

        private ViewEntry(Map<ModelResourceLocation, BakedModel> registry, ModelResourceLocation location) {
            this.registry = registry;
            this.location = location;
        }

        @Override
        public ModelResourceLocation getKey() {
            return this.location;
        }

        @Override
        public BakedModel getValue() {
            return this.registry.get(this.location);
        }

        @Override
        public BakedModel setValue(BakedModel value) {
            return this.registry.put(this.location, value);
        }
    }
}
