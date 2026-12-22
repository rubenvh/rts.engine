(ns rts.domain.economy
  (:require
   [rts.domain.grid :refer [terrain-at]]
   [rts.domain.time :refer [season-of ticks-per-day]]))

(def yields {:spring 1 :summer 2 :autumn 1 :winter 0})
(def units-fed-per-forager 2)
(def food-per-unit (max 1 (quot ticks-per-day units-fed-per-forager)))
(defn food-consumption [units] (* food-per-unit (count units)))

(defn gather [state]
  (let [{:keys [units grid deposits]} state
        tick (get-in state [:time :tick] 0)]
    (->> (vals units)
         (filter #(and (= :forager (:type %))
                       (= :forest (terrain-at grid (:position %)))
                       (not (seq (:path %))) ; not moving
                       ))
         (reduce (fn [acc unit]
                   (let [{:keys [events deposits]} acc
                         position (:position unit)
                         deposit (get-in deposits [position :food] 0)
                         yield ((season-of tick) yields)]
                     {:deposits (assoc-in deposits [position :food] (max 0 (- deposit yield)))
                      :events (cons
                               {:type :food-gathered
                                :position (:position unit)
                                :amount (min yield deposit)} events)}))
                 {:deposits deposits :events ()})
         :events
         (filter (comp pos? :amount)))))
