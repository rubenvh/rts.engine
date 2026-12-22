(ns rts.domain.terrain)

(def properties {:grass {:move-cost 1}
                 :forest {:move-cost 3
                          :deposits {:food {:max 50 :regrow-ticks 1000}}}
                 :water {}})

(defn move-cost [terrain]
  (get-in properties [terrain :move-cost]))

(defn terrain-deposits [terrain]
  (get-in properties [terrain :deposits]))

(defn passable? [terrain]
  (some? (move-cost terrain)))

