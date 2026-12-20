(ns rts.domain.state)

(defn evolve [state event]
  (case (:type event)
    :time-passed
    (update-in state [:time :tick] (fnil inc 0))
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


