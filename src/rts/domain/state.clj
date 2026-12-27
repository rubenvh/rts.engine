(ns rts.domain.state
  (:require
   [rts.domain.grid :refer [in-bounds? terrain-at]]
   [rts.domain.terrain :refer [terrain-deposits]]))

(defn evolve [state event]
  (case (:type event)
    :time-passed
    (update-in state [:time :tick] (fnil inc 0))
    :deposits-regrown
    (update state :deposits
                  (partial merge-with (partial merge-with +) (:changes event)))
    :unit-spawned
    (assoc-in state [:units (:unit-id event)] {:id (:unit-id event) :type (:unit-type event) :position (:position event) :path []})
    :unit-destination-calculated
    (assoc-in state [:units (:unit-id event) :path] (:path event))
    :unit-moved
    (cond-> state
      true (assoc-in [:units (:unit-id event) :position] (:position event))
      (contains? event :path) (assoc-in [:units (:unit-id event) :path] (:path event)))
    :food-gathered
    (let [{:keys [position amount]} event]
      (-> state
          (update-in [:resources :food] (fnil + 0) amount)
          (cond->
           position (update-in [:deposits position :food] - amount))))
    :food-consumed
    (update-in state [:resources :food] (fnil (fn [s n] (max 0 (- s n))) 0) (:amount event))
    state))

(defn unit-at [state pos]
  (let [{:keys [units]} state]
    (first (some #(when (= pos (:position (second %))) %) units))))

(defn tile-info [state pos]
  (let [{:keys [grid]} state
        {:keys [width height]} grid
        terrain (terrain-at grid pos)
        deposits (into {} (for [[kind {capacity :capacity}] (terrain-deposits terrain)]
                            {kind {:capacity capacity :amount (get-in state [:deposits pos kind] 0)}}))]
    (when (in-bounds? pos width height)
      {:terrain terrain :deposits deposits})))
