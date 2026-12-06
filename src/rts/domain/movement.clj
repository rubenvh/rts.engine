(ns rts.domain.movement
  (:require
   [rts.domain.grid :refer [adjacent? terrain-at]]
   [rts.domain.pathfinding :refer [find-path]]
   [rts.domain.terrain :refer [passable?]]))

(defn step-unit-on-path [unit grid]
  (let [unit-id (:id unit)
        [next & future] (:path unit)]
    (cond (not (some? next))
          []
          (and (adjacent? next (:position unit))
               (passable? (terrain-at grid next)))
          [{:type :unit-moved
            :unit-id unit-id
            :position next
            :path future}]
          :else
          (let [path (find-path grid #(passable? (terrain-at grid %)) (:position unit) (last future))]
            (if (some? path) [{:type :unit-destination-calculated
                               :unit-id unit-id
                               :path (rest path)}]
                [])))))