(ns rts.domain.regrowth
  (:require
   [rts.domain.grid :refer [coords]]
   [rts.domain.state :refer [tile-info]]
   [rts.domain.time :refer [season-of]]))

(def growth-rates {:food {:spring 0.01 :summer 0.03 :autumn 0.0 :winter -0.1}})

(defn regrown [kind amount capacity season]
  (let [rate (get-in growth-rates [kind season] 0)]
    (-> rate
        (* capacity)
        (+ amount)
        (min capacity)
        (max 0))))

(defn- tile-changes [season pos deposits]
  (let [changes  (into {}
                       (for [[kind {:keys [capacity amount]}] deposits
                             :let  [new-amount (regrown kind amount capacity season)
                                    delta (- new-amount amount)]
                             :when (not (zero? delta))]
                         {kind delta}))]
    (when (seq changes)
      {pos changes})))

(defn regrowth-events [state]
  (let [grid (:grid state)
        season (season-of (get-in state [:time :tick] 0))
        positions (coords (:width grid) (:height grid))
        changes (into {}
                      (keep (fn [pos] (tile-changes season pos (:deposits (tile-info state pos))))
                            positions))]
    (if (seq changes)
      [{:type :deposits-regrown :changes changes}]
      [])))


